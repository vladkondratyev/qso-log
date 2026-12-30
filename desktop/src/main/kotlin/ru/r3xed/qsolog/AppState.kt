package ru.r3xed.qsolog

import ru.r3xed.qsolog.menu.MenuButtons
import ru.r3xed.qsolog.menu.MenuFn
import ru.r3xed.qsolog.menu.MenuLayout
import ru.r3xed.qsolog.menu.MenuOffer
import ru.r3xed.qsolog.menu.MenuSetupAt
import androidx.compose.foundation.ScrollState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import ru.r3xed.qsolog.cat.CatConfig
import ru.r3xed.qsolog.cat.CatFormat
import ru.r3xed.qsolog.cat.CatModes
import ru.r3xed.qsolog.cat.CatSession
import ru.r3xed.qsolog.cat.CatStatus
import ru.r3xed.qsolog.cat.RigState
import ru.r3xed.qsolog.cat.BandPlan
import ru.r3xed.qsolog.cat.CatCommand
import ru.r3xed.qsolog.cat.RadioMode
import ru.r3xed.qsolog.cw.CwConfig
import ru.r3xed.qsolog.cw.CwKeyer
import ru.r3xed.qsolog.cw.CwMacros
import ru.r3xed.qsolog.cw.CwState
import ru.r3xed.qsolog.data.StartApp
import ru.r3xed.qsolog.data.StartApps
import ru.r3xed.qsolog.keys.Chord
import ru.r3xed.qsolog.keys.KeyAction
import ru.r3xed.qsolog.keys.KeyMap
import ru.r3xed.qsolog.data.Adif
import ru.r3xed.qsolog.data.Callsign
import ru.r3xed.qsolog.digi.DigiConfig
import ru.r3xed.qsolog.digi.DigiListener
import ru.r3xed.qsolog.digi.DigiStatus
import ru.r3xed.qsolog.data.AdifLabels
import ru.r3xed.qsolog.data.BANDS
import ru.r3xed.qsolog.data.Cabrillo
import ru.r3xed.qsolog.data.ExportFormat
import ru.r3xed.qsolog.data.CallHistory
import ru.r3xed.qsolog.data.CallCommand
import ru.r3xed.qsolog.data.SearchEntry
import ru.r3xed.qsolog.data.SearchHistory
import ru.r3xed.qsolog.data.SearchSource
import ru.r3xed.qsolog.data.HistoryFilter
import ru.r3xed.qsolog.data.HistorySort
import ru.r3xed.qsolog.data.HistoryView
import ru.r3xed.qsolog.data.HISTORY_FIELDS
import ru.r3xed.qsolog.data.MyStation
import ru.r3xed.qsolog.data.MyStations
import ru.r3xed.qsolog.data.DxCluster
import ru.r3xed.qsolog.data.DxClusterConfig
import ru.r3xed.qsolog.data.DxSpot
import ru.r3xed.qsolog.data.DxStatus
import ru.r3xed.qsolog.data.MODES
import ru.r3xed.qsolog.data.QrzInfo
import ru.r3xed.qsolog.data.Csv
import ru.r3xed.qsolog.data.Geo
import ru.r3xed.qsolog.data.HamQth
import ru.r3xed.qsolog.data.approxPosition
import ru.r3xed.qsolog.data.LatLon
import ru.r3xed.qsolog.data.QrzClient
import ru.r3xed.qsolog.data.QrzSite
import ru.r3xed.qsolog.data.QrzCom
import ru.r3xed.qsolog.data.complete
import ru.r3xed.qsolog.data.fillFrom
import ru.r3xed.qsolog.data.Contest
import ru.r3xed.qsolog.data.ContestBook
import ru.r3xed.qsolog.data.ContestMode
import ru.r3xed.qsolog.data.Dupes
import ru.r3xed.qsolog.data.SheetSync
import ru.r3xed.qsolog.data.StatBucket
import ru.r3xed.qsolog.data.StatFilter
import ru.r3xed.qsolog.data.SyncState
import ru.r3xed.qsolog.data.QrzException
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.data.StationSettings
import ru.r3xed.qsolog.data.bandForFreq
import ru.r3xed.qsolog.data.freqMhz
import ru.r3xed.qsolog.data.normalizeFreq
import ru.r3xed.qsolog.data.defaultRst
import ru.r3xed.qsolog.data.withDistance
import ru.r3xed.qsolog.digi.withCard
import ru.r3xed.qsolog.ui.MapCamera
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

enum class Pane {
    Empty, Edit, Settings, Map, Welcome, Reference,
    /** FT8 and FT4 from the transceiver's sound. */
    Ft8,
    /** The simplified contact card of the contest mode. */
    Contest,
    /** Charts of the log: bands, modes, days, stations… */
    Dashboard,
    /** Stations looked up but not logged. */
    History,
    /** The contest book: contests with their time and tours; in the ⋮ menu while contest mode is on. */
    Contests,
    /** Spots from the DX cluster, marked against the log. */
    DxCluster,
    /** Award tracking: DXCC, WAZ, WAS, regions of Russia, RDA. */
    Awards,
    /** Band conditions from free services, seen from the station's QTH. */
    Propagation,
    /** Passes of the amateur satellites over the station. */
    Satellites,
}

/** A map layer and the service it comes from. */
val MAP_LAYER_SOURCE = mapOf("muf" to setOf("kc2g"), "drap" to setOf("drap"), "aurora" to setOf("aurora"), "heard" to setOf("psk", "wspr"))

/** The contest card's message when the received number is missing; the card then puts the cursor in that field. */
val CONTEST_RCVD_ERROR get() = tr("Введите принятый код")

/** The new contacts waiting for HAMLOG (numbers, comma-separated); this computer's own. */
private const val HAMLOG_QUEUE = "hamlog_queue"

/** Callsign length at which the QRZ.ru / HamQTH lookup starts. */
const val MIN_LOOKUP_LENGTH = 4

/** The windows that can have a scale of their own (AppState.windowScales). */
val WINDOW_NAMES = listOf("card", "dx", "bandmap")

/** A log search that looks like a callsign: 4–6 Latin letters and digits, at least one of each. */
private val SEARCH_CALL = Regex("^(?=.*[A-Z])(?=.*\\d)[A-Z0-9]{4,6}$")

sealed interface SearchLookup {
    data object Idle : SearchLookup
    data class Searching(val call: String) : SearchLookup
    data class NotFound(val call: String) : SearchLookup
    data object NoAccount : SearchLookup
    data class Failed(val message: String) : SearchLookup
}

/** Records for a contest report: [only] the picked ones, or the whole log when null. */
data class ContestTarget(val only: Set<Long>?)

/** The ADIF / CSV export dialog: which format, for [only] records picked in the log (null = the whole log). */
data class ExportTarget(val format: ExportFormat, val only: Set<Long>?)

/** Records the online-logbook upload is for; null = the whole log. */
data class UploadTarget(val only: Set<Long>?)

enum class ThemeMode(private val ru: String) {
    SYSTEM("Как в системе"), // no-tr
    LIGHT("Светлая"), // no-tr
    DARK("Тёмная"), // no-tr
    CUSTOM("Своя тема"), // no-tr
    ;

    val label: String get() = tr(ru)
}

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object UpToDate : UpdateState
    data class Available(val release: DesktopRelease) : UpdateState
    data class Failed(val message: String) : UpdateState
}

enum class SortBy(private val ru: String, val defaultDesc: Boolean) {
    DATE("Дата", true), // no-tr
    DISTANCE("Км", true), // no-tr
    CALL("Позывной", false), // no-tr
    BAND("Диапазон", false), // no-tr
    ;

    val label: String get() = tr(ru)
}

/** Desktop counterpart of the Android AppViewModel. */
class AppState {
    internal val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val db = QsoDb()
    private val prefs = Settings().also { FileDirs.prefs = it }

    /** Interface language, set before anything builds a text. Changing it re-creates the screen (key in the root). */
    var language by mutableStateOf(I18n.fromCode(prefs.language).also { I18n.chosen = it }); private set

    fun changeLanguage(l: Lang) {
        I18n.chosen = l
        prefs.language = l.code
        language = l
    }
    val voice = VoiceNotes()

    /**
     * Station photos kept on this device only: a saved contact's by its UID, a search history entry's by its callsign
     * (folder "history"). Plain files in the app's folder — not in the log, ADIF, backups or any sync.
     */
    private val photos = ru.r3xed.qsolog.data.QsoPhotos(java.io.File(AppDirs.data, "photos"))
    private val historyPhotos = ru.r3xed.qsolog.data.QsoPhotos(java.io.File(java.io.File(AppDirs.data, "photos"), "history"))

    /** The photo just shown in the card, if it is [call]'s. */
    private fun lookupPhoto(call: String): String =
        (lookup as? Lookup.Found)?.info?.takeIf { it.call.equals(call, ignoreCase = true) }?.photo.orEmpty()

    /** Downloads [url] and keeps it as the photo of the saved contact [id]. */
    private fun keepPhoto(id: Long, url: String, call: String = "") {
        if (url.isBlank() && call.isBlank()) return
        scope.launch(Dispatchers.IO) {
            val uid = db.get(id)?.uid.orEmpty()
            if (uid.isBlank()) return@launch
            // No link from the callbook: the photo found in the new card with "Обновить фото" (see [refreshPhoto]).
            if (url.isBlank()) historyPhotos.file(call.uppercase())?.let { photos.save(uid, it.readBytes()); savedPhotoTick++ }
            else ru.r3xed.qsolog.data.QsoPhotos.download(url)?.let { photos.save(uid, it) }
        }
    }

    /** "Загрузить фото": the photo of a saved contact is being fetched; [savedPhotoTick] grows when it is there. */
    var photoLoading by mutableStateOf(false); private set
    var savedPhotoTick by mutableStateOf(0); private set

    /**
     * A contact saved before photos were kept (or with no photo then): the callbooks are asked for [call] now, the photo
     * is downloaded and kept with the contact [id] on this device.
     */
    fun fetchSavedPhoto(id: Long, call: String) {
        if (photoLoading || id == 0L || call.isBlank()) return
        photoLoading = true
        scope.launch {
            val problem = withContext(Dispatchers.IO) {
                try {
                    val uid = db.get(id)?.uid.orEmpty()
                    // What this device has first: the search history, another contact with the station.
                    val home = Callsign.home(call.uppercase())
                    val here = historyPhotos.file(call.uppercase()) ?: historyPhotos.file(home)
                        ?: allQsos.asSequence().filter { it.id != id && Callsign.home(it.call.uppercase()) == home }.firstNotNullOfOrNull { photos.file(it.uid) }
                    val url = if (here != null || !hasQrzAccount) "" else qrzLookup(call)?.photo.orEmpty()
                    when {
                        uid.isBlank() -> tr("Связь не найдена в журнале")
                        here != null -> { photos.save(uid, here.readBytes()); null }
                        !hasQrzAccount -> tr("На этом устройстве фото %s нет. Чтобы искать в справочниках, войдите в QRZ.ru, QRZ.com или HamQTH в настройках", call)
                        url.isBlank() -> tr("В справочниках нет фото %s", call)
                        else -> ru.r3xed.qsolog.data.QsoPhotos.download(url)?.let { photos.save(uid, it); null }
                            ?: tr("Фото не скачалось, попробуйте позже")
                    }
                } catch (e: kotlinx.coroutines.CancellationException) {
                    throw e
                } catch (e: Exception) {
                    e.message ?: tr("Справочник не ответил, попробуйте позже")
                }
            }
            photoLoading = false
            savedPhotoTick++
            problem?.let { say(it) }
        }
    }

    /**
     * One's own picture as the station's photo ([read] gives it, made smaller): kept like a found one, on this device
     * only — with the saved contact [id], or by the callsign for a new one.
     */
    fun ownPhoto(id: Long, call: String, read: () -> ByteArray?) {
        if (call.isBlank()) return
        scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = read() ?: return@runCatching false
                    val uid = if (id == 0L) "" else db.get(id)?.uid.orEmpty()
                    if (uid.isNotBlank()) photos.save(uid, bytes) else historyPhotos.save(call.uppercase(), bytes)
                    true
                }.getOrDefault(false)
            }
            savedPhotoTick++
            say(if (ok) tr("Фото добавлено") else tr("Не удалось открыть этот файл как фото"))
        }
    }

    /** The callsign whose photo was looked for last without success, and what to write in the photo's place. */
    var photoNote by mutableStateOf<Pair<String, String>?>(null); private set

    /** Callsigns whose photo the callbooks were asked for by themselves since the start: once each. */
    private val photoAsked = HashSet<String>()

    /**
     * "Обновить фото" of the table mode's card: the photo of [call] for a new contact ([id] 0) or a saved one. First
     * what this device has (the search history, other contacts with the station), then the callbooks. [byItself]: the card
     * looks without being asked, so it says nothing, and asks the callbooks only for a saved contact, once for a callsign.
     */
    fun refreshPhoto(id: Long, call: String, byItself: Boolean = false) {
        if (photoLoading || call.length < 3) return
        val key = call.uppercase()
        // Looked for already: the place keeps saying so until it is clicked.
        if (byItself && photoNote?.first == key) return
        photoLoading = true
        photoNote = null
        scope.launch {
            var note = tr("Фото не получено")
            var asked = false
            val problem = try {
                withContext(Dispatchers.IO) {
                    val uid = if (id == 0L) "" else db.get(id)?.uid.orEmpty()
                    val home = Callsign.home(key)
                    val here = historyPhotos.file(key) ?: historyPhotos.file(home)
                        ?: allQsos.asSequence().filter { it.id != id && Callsign.home(it.call.uppercase()) == home }.firstNotNullOfOrNull { photos.file(it.uid) }
                    val ask = !byItself || (id != 0L && hasQrzAccount && synchronized(photoAsked) { photoAsked.add(home) })
                    asked = here == null && ask
                    val url = if (asked) qrzLookup(call)?.photo.orEmpty() else ""
                    val bytes = here?.readBytes() ?: url.ifBlank { null }?.let { ru.r3xed.qsolog.data.QsoPhotos.download(it) }
                    when {
                        bytes != null -> { if (uid.isNotBlank()) photos.save(uid, bytes) else historyPhotos.save(key, bytes); null }
                        url.isBlank() -> { note = tr("Фото не найдено"); tr("В справочниках нет фото %s", call) }
                        else -> tr("Фото не скачалось, попробуйте позже")
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: tr("Справочник не ответил, попробуйте позже")
            } finally {
                photoLoading = false
            }
            savedPhotoTick++
            if (problem != null && asked) photoNote = key to note
            if (!byItself) problem?.let { say(it) }
        }
    }

    /** "file:…" of the photo this device keeps for the saved contact [id], or "". */
    fun savedPhoto(id: Long): String {
        if (id == 0L) return ""
        val uid = db.get(id)?.uid.orEmpty()
        return photos.file(uid)?.toURI()?.toString().orEmpty()
    }

    /** "file:…" of the photo kept for [call] in the search history, or "". */
    fun historyPhoto(call: String): String = historyPhotos.file(call.uppercase())?.toURI()?.toString().orEmpty()

    private fun keepHistoryPhoto(call: String, url: String) {
        if (url.isBlank() || call.isBlank()) return
        scope.launch(Dispatchers.IO) { ru.r3xed.qsolog.data.QsoPhotos.download(url)?.let { historyPhotos.save(call.uppercase(), it) } }
    }

    var settings by mutableStateOf(prefs.load()); private set

    // ---------- my stations ----------

    /** "Мои станции": the one in work is also in [settings]; there is always one, made from the settings at first. */
    var stations by mutableStateOf(MyStations.decode(prefs.stations).ifEmpty { listOf(MyStations.of(settings, "1")) }); private set
    var activeStationId by mutableStateOf(prefs.activeStation.takeIf { id -> stations.any { it.id == id } } ?: stations.first().id); private set
    val activeStation: MyStation get() = stations.firstOrNull { it.id == activeStationId } ?: stations.first()

    /** Callsigns of the stations: two or more bring the "Станция" filter to the log. */
    val stationCalls: List<String> get() = MyStations.calls(stations)

    /** The log shows only the contacts made under this callsign of mine; null — all of them. */
    var stationFilter by mutableStateOf<String?>(activeStation.call.trim().uppercase().takeIf { it.isNotBlank() && stationCalls.size > 1 }); private set

    fun changeStationFilter(call: String?) {
        stationFilter = call
        filterLog()
    }

    private fun saveStations(list: List<MyStation>) {
        stations = list
        prefs.stations = MyStations.encode(list)
    }

    /** What was typed into "Моя станция" belongs to the station in work. */
    private fun syncActiveStation(s: StationSettings) {
        val a = activeStation
        val now = MyStations.of(s, a.id, a.title, a.autoLocator)
        if (now != a) saveStations(stations.map { if (it.id == a.id) now else it })
    }

    /** Another station in work: its callsign, locator, power and station fields go into every new contact. */
    fun switchStation(id: String) {
        if (id == activeStationId) return
        val st = stations.firstOrNull { it.id == id } ?: return
        activeStationId = id
        prefs.activeStation = id
        updateSettings(MyStations.apply(settings, st))
        onStationSwitched(st)
    }

    /**
     * A section or an action by its key: not over an open card, whose typing it would leave behind — the card says
     * so instead.
     */
    fun outsideCard(block: () -> Unit) {
        if (pane == Pane.Edit || pane == Pane.Contest) say(tr("Сначала запишите или закройте карточку (Esc)")) else block()
    }

    /** Ctrl+Shift+N: the next of one's stations in work, round; SWL said, so a listener's report is not logged unawares. */
    fun nextStation() {
        if (stations.size < 2) { say(tr("Станция одна: вторую (например, номер наблюдателя SWL) добавьте в настройках, «Мои станции»")); return }
        val i = stations.indexOfFirst { it.id == activeStationId }
        val st = stations[(i + 1).mod(stations.size)]
        switchStation(st.id)
        say(tr("В работе: %s", st.call.ifBlank { st.title }) + if (ru.r3xed.qsolog.data.Swl.isSwl(st.station)) " · SWL" else "")
    }

    /** Ctrl+O: the window opens its file dialog for the ADIF import when this grows. */
    var importAdifTick by mutableStateOf(0)

    /** "Добавить станцию": the callsign, power and station fields of the one in work, a new name; it goes to work. */
    fun addStation() {
        val a = activeStation
        val id = java.util.UUID.randomUUID().toString()
        saveStations(stations + a.copy(id = id, title = tr("Станция %s", stations.size + 1), locator = "", qth = "", autoLocator = false))
        switchStation(id)
    }

    fun deleteStation(id: String) {
        if (stations.size < 2) return
        if (id == activeStationId) switchStation(stations.first { it.id != id }.id)
        saveStations(stations.filter { it.id != id })
        if (stationFilter != null && stationFilter !in stationCalls) changeStationFilter(null)
    }

    fun renameStation(title: String) {
        val a = activeStation
        saveStations(stations.map { if (it.id == a.id) it.copy(title = title) else it })
    }

    /** The phone takes the locator from its location; the computer has no such switch. */
    /** The log follows the station in work: its contacts only ("Станция: все" in the chip shows them all again). */
    private fun onStationSwitched(st: MyStation) {
        val call = st.call.trim().uppercase()
        if (stationCalls.size > 1 && call.isNotBlank() && call in stationCalls) changeStationFilter(call)
    }

    private val qrz = QrzClient { settings.qrzLogin to settings.qrzPassword }
    private val qrzSite = QrzSite { settings.qrzSiteEmail to settings.qrzSitePassword }
    private val qrzCom = QrzCom { settings.qrzComLogin to settings.qrzComPassword }
    private val qrzComXml = ru.r3xed.qsolog.data.QrzComXml { settings.qrzComXmlLogin to settings.qrzComXmlPassword }
    private val hamqthBook = ru.r3xed.qsolog.data.HamQthBook { settings.hamqthLogin to settings.hamqthPassword }
    private val qrzCq = ru.r3xed.qsolog.data.QrzCq { settings.qrzcqLogin to settings.qrzcqPassword }

    /** Some callsign account is set: the QRZ.ru XML API (preferred), the QRZ.ru site's e-mail login, QRZ.com, HamQTH or QRZCQ. */
    val hasQrzAccount get() = settings.qrzLogin.isNotBlank() || settings.qrzSiteEmail.isNotBlank() || settings.qrzComLogin.isNotBlank() || settings.qrzComXmlLogin.isNotBlank() ||
        settings.hamqthLogin.isNotBlank() || settings.qrzcqLogin.isNotBlank()

    /**
     * Station data for a callsign, from every callbook with an account at once: QRZ.ru (the XML API, or the site's
     * callsign page when the API is not set or failed), QRZ.com's XML API, the QRZ.com site, HamQTH and QRZCQ. The
     * answers go in this order: the first is the card's, an answer without the QTH or the station's position is completed
     * from the next ones. Null: known to none of them.
     */
    private suspend fun qrzLookup(call: String, stillWanted: () -> Boolean = { true }): QrzInfo? {
        // Callbooks know R0DEMO, not R0DEMO/P or DL/R0DEMO; the card keeps the callsign as typed.
        val home = Callsign.home(call)
        // Every callbook with an account is asked at once; the answers are used in this order, whichever comes first.
        val books = buildList<Pair<SearchSource, suspend () -> QrzInfo?>> {
            if (settings.qrzLogin.isNotBlank() || settings.qrzSiteEmail.isNotBlank()) add(SearchSource.QRZ_RU to {
                // The XML API gives no RDA district: for a Russian station it is read from the callsign page of the site.
                // The site is the same database as the API: asked only when the API is not set or failed.
                val api = if (settings.qrzLogin.isBlank()) null else runCatching { qrz.lookup(home, stillWanted)?.let { qrzSite.withRda(it) } }
                    .onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }
                when {
                    api != null && api.isSuccess -> api.getOrNull()
                    settings.qrzSiteEmail.isNotBlank() -> try {
                        qrzSite.lookup(home)?.copy(source = SearchSource.QRZ_RU_SITE.key)
                    } catch (e: QrzException) {
                        throw api?.exceptionOrNull() ?: e
                    }
                    else -> throw api!!.exceptionOrNull()!!
                }
            })
            if (settings.qrzComXmlLogin.isNotBlank()) add(SearchSource.QRZ_COM_XML to { qrzComXml.lookup(home) })
            if (settings.qrzComLogin.isNotBlank()) add(SearchSource.QRZ_COM to { qrzCom.lookup(home) })
            if (settings.hamqthLogin.isNotBlank()) add(SearchSource.HAMQTH_BOOK to { hamqthBook.lookup(home) })
            if (settings.qrzcqLogin.isNotBlank()) add(SearchSource.QRZCQ to { qrzCq.lookup(home) })
        }
        if (books.isEmpty()) throw QrzException(403, tr("Укажите учётную запись QRZ.ru в настройках"))
        val info = ru.r3xed.qsolog.data.lookupAll(books) ?: return null
        // "Латиница": name, QTH, region in passport transliteration; the country by its DXCC name.
        return if (latinLookup) ru.r3xed.qsolog.data.Translit.info(info, ru.r3xed.qsolog.data.Cty.lookup(home)?.entity?.name) else info
    }

    /** Region and RDA (QRZ.ru site), region and zones (QRZ.com) into ADIF STATE / CNTY / CQZ / ITUZ unless the card has them. */
    private fun withQrzExtras(adif: Map<String, String>, info: QrzInfo): Map<String, String> =
        adif + listOf("STATE" to info.region, "CNTY" to info.rda, "CQZ" to info.cqZone, "ITUZ" to info.ituZone, "IOTA" to info.iota)
            .filter { (k, v) -> v.isNotBlank() && adif[k].isNullOrBlank() }

    var pane by mutableStateOf(Pane.Empty)
    var query by mutableStateOf(""); private set
    var qsos by mutableStateOf<List<Qso>>(emptyList()); private set
    /** The whole log regardless of the search, for the map. */
    var allQsos by mutableStateOf<List<Qso>>(emptyList()); private set
    /** One reading of the log at a time (declared here: the constructor below already reads it). */
    private val readLock = Mutex()

    /** The districts of the award RDA in the log; counted when the card first needs them, again after the log changes. */
    val rdaWorked: Set<String> by androidx.compose.runtime.derivedStateOf { ru.r3xed.qsolog.data.Rda.worked(allQsos) }
    var total by mutableStateOf(0); private set

    /** Records picked with a long press or ⌘/Ctrl-click; non-empty means the log is in selection mode. */
    var selected by mutableStateOf<Set<Long>>(emptySet()); private set
    val selecting get() = selected.isNotEmpty()

    fun toggleSelected(id: Long) {
        selected = if (id in selected) selected - id else selected + id
        selectAnchor = id
    }

    /** The record picked last: Shift-click picks everything from it to the clicked one. */
    private var selectAnchor: Long? = null

    /** Shift-click: the records of [order] (as the log or table shows them) from the last picked one to [id] join the selection. */
    fun selectRange(order: List<Long>, id: Long) {
        val from = selectAnchor?.let(order::indexOf)?.takeIf { it >= 0 }
        val to = order.indexOf(id)
        if (from == null || to < 0) return toggleSelected(id)
        selected = selected + order.subList(minOf(from, to), maxOf(from, to) + 1)
        selectAnchor = id
    }

    /** Everything the log currently shows (the search applies). */
    fun selectAllShown() {
        selected = qsos.map { it.id }.toSet()
    }

    /** "Выбрать записи…" (by dates, bands, modes) is open. */
    var showSelect by mutableStateOf(false)

    /** The contacts found by "Выбрать записи…" become the selection, whatever the search shows. */
    fun selectIds(ids: Set<Long>) {
        showSelect = false
        showTransfer = false
        selected = ids
    }

    fun clearSelection() {
        selected = emptySet()
    }

    var enabledBands by mutableStateOf(prefs.enabledBands); private set
    var enabledModes by mutableStateOf(prefs.enabledModes); private set

    // At least one band and one mode stay on: the card needs something to pick. The switch simply does not move.
    fun setBandEnabled(band: String, on: Boolean) {
        if (!on && enabledBands.count { it in BANDS && it != band } == 0) {
            say(tr("Должен быть включён хотя бы один диапазон"))
            return
        }
        enabledBands = if (on) enabledBands + band else enabledBands - band
        prefs.enabledBands = enabledBands
    }

    fun setModeEnabled(mode: String, on: Boolean) {
        if (!on && enabledModes.count { it in MODES && it != mode } == 0) {
            say(tr("Должен быть включён хотя бы один вид связи"))
            return
        }
        enabledModes = if (on) enabledModes + mode else enabledModes - mode
        prefs.enabledModes = enabledModes
    }

    // The log always opens by date, newest on top; another sort lasts only until the app is closed.
    var sortBy by mutableStateOf(SortBy.DATE); private set
    var sortDesc by mutableStateOf(true); private set

    /** A click on the current sort flips its direction; a click on another one selects it with its natural direction. */
    fun sort(by: SortBy) {
        if (by == sortBy) sortDesc = !sortDesc else { sortBy = by; sortDesc = by.defaultDesc }
    }

    /** Last view of the QSO map, kept while the app runs so returning from a card shows the same place. */
    var mapCamera: MapCamera? = null

    /** Where closing the contact card returns to: the empty pane or the map. */
    private var editReturn = Pane.Empty

    /** Recording started by holding "Новый QSO"; the value is the start time. */
    var recordingSince by mutableStateOf<Long?>(null); private set

    /** Bumped when a new contact is saved; the log scrolls to its row ([newSavedId]) to show it. */
    var newSavedTick by mutableStateOf(0); private set

    /** The contact just saved: the list and the table scroll to its row wherever the sort puts it (wish 08.12.2026). */
    var newSavedId by mutableStateOf<Long?>(null); private set

    var hamqthEnabled by mutableStateOf(prefs.hamqthEnabled); private set

    /** "Время связи": false — when the card was opened (default), true — when it is saved. */
    var timeOnSave by mutableStateOf(prefs.timeOnSave); private set

    fun changeTimeOnSave(on: Boolean) {
        timeOnSave = on
        prefs.timeOnSave = on
    }

    fun setHamqth(on: Boolean) {
        hamqthEnabled = on
        prefs.hamqthEnabled = on
    }

    /** The log in two-line rows: more contacts on the screen. Esc on «Готов к записи» switches it. */
    /** "Отдельное окно: карточка QSO": the card in a window of its own (Main.kt), the log stays in the main one. */
    var separateCard by mutableStateOf(prefs.separateCard); private set

    fun toggleSeparateCard() {
        separateCard = !separateCard
        prefs.separateCard = separateCard
    }

    /** "Отдельное окно: DX-кластер": the cluster in a window of its own, apart from the card's (wish 07.12.2026). */
    var separateDx by mutableStateOf(prefs.separateDx); private set

    fun toggleSeparateDx() {
        separateDx = !separateDx
        prefs.separateDx = separateDx
        // The cluster open in the pane moves to its window, and back.
        if (separateDx && pane == Pane.DxCluster) { pane = Pane.Empty; dxWindowOpen = true }
        else if (!separateDx && dxWindowOpen) { dxWindowOpen = false; pane = Pane.DxCluster }
    }

    /**
     * Each window's own scale (wish 07.12.2026): "card", "dx", "bandmap" — percent, 0 — as the main window.
     * ⌘+ ⌘− ⌘0 and ⌘ with the wheel scale the window that has the keyboard ([activeWindow]).
     */
    var windowScales by mutableStateOf(WINDOW_NAMES.associateWith { prefs.text("window_${it}_scale").toIntOrNull() ?: 0 }); private set

    /** The window the user works in: "main", "card", "dx" or "bandmap" (Main.kt sets it when a window gets the focus). */
    var activeWindow by mutableStateOf("main")

    /** The scale [name]'s window is drawn at: its own, or the main window's. */
    fun windowScale(name: String): ru.r3xed.qsolog.data.UiScale =
        windowScales[name]?.takeIf { it > 0 }?.let { ru.r3xed.qsolog.data.UiScale.of(it, ru.r3xed.qsolog.data.UiScale.DESKTOP) } ?: uiScale

    /** [s] null: [name]'s window follows the main one again. */
    fun changeWindowScale(name: String, s: ru.r3xed.qsolog.data.UiScale?) {
        windowScales = windowScales + (name to (s?.percent ?: 0))
        prefs.putText("window_${name}_scale", (s?.percent ?: 0).toString())
    }

    /** The window ⌘+ ⌘− ⌘0 act on: a window of its own that is open and has the keyboard, else the main one. */
    private val zoomWindow: String?
        get() = activeWindow.takeIf { w ->
            when (w) {
                "card" -> separateCard && (pane == Pane.Edit || pane == Pane.Contest)
                "dx" -> separateDx && dxWindowOpen
                "bandmap" -> bandmapOpen
                else -> false
            }
        }

    /** The scale of the window the keys act on (the menu shows it). */
    val activeScale: ru.r3xed.qsolog.data.UiScale get() = zoomWindow?.let(::windowScale) ?: uiScale

    /** "Простой интерфейс": the menus show the everyday items; a feature in use shows its items again. */
    var simpleUi by mutableStateOf(prefs.simpleUi); private set

    fun changeSimpleUi(on: Boolean) {
        simpleUi = on
        prefs.simpleUi = on
    }

    /** "Настройка меню": the ⋮ menu arranged by the user; null — the usual one (short in «Простой интерфейс»). */
    var menuLayout by mutableStateOf(MenuLayout.decode(prefs.text("ui_menu"))); private set
    val menuNow: MenuLayout get() = menuLayout ?: MenuLayout.usual(phone = false, simple = simpleUi)

    fun changeMenu(l: MenuLayout?) {
        menuLayout = l
        prefs.putText("ui_menu", l?.encode().orEmpty())
    }

    /** The setup is open: at its top or at «Нет в меню». */
    /** «Возможности»: what the program can do. */
    var showFeatures by mutableStateOf(false)

    var menuSetup by mutableStateOf<MenuSetupAt?>(null)
        private set
    /** New functions are marked in «Нет в меню» until the list has been looked at. */
    var menuFresh by mutableStateOf(emptySet<String>()); private set

    fun openMenuSetup(at: MenuSetupAt = MenuSetupAt.TOP) {
        menuFresh = MenuOffer.functions(false, menuNow, false, prefs.text("ui_fresh")).map { it.id }.toSet()
        prefs.putText("ui_fresh", MenuOffer.DONE)
        menuSetup = at
    }
    fun closeMenuSetup() { menuSetup = null }

    /** The bottom line's own buttons (none to begin with), and whether they are being arranged now. */
    var buttons by mutableStateOf(MenuButtons.decode(prefs.text("ui_buttons"), phone = false)); private set
    var editButtons by mutableStateOf(false)

    /** Null — the usual buttons. */
    fun changeButtons(ids: List<String>?) {
        buttons = ids ?: emptyList()
        prefs.putText("ui_buttons", MenuButtons.encode(buttons))
    }

    /** A button of the bottom line; false — it is one of the commands, the caller runs it. */
    fun runButton(id: String): Boolean {
        if (id.startsWith(MenuFn.CMD)) return false
        lackOf(id)?.let { why -> say(why); configureFn(id); return true }
        runFn(id)
        return true
    }

    /** The tab «Справка» opens at; -1 — its usual one. */
    var referenceTab by mutableStateOf(-1); private set

    /** Does what a menu line or a bottom button says. */
    fun runFn(id: String) {
        MenuFn.referenceTab(id)?.let { outsideCard { referenceTab = it; pane = Pane.Reference }; return }
        when (id) {
            "contest" -> toggleContestMode()
            "contests" -> outsideCard(::openContests)
            "dashboard" -> openDashboard()
            "map" -> openMap()
            "dx" -> openDxCluster()
            "bandmap" -> openBandmap()
            "rig" -> showRigPanel = true
            "propagation" -> openPropagation()
            "ft8" -> openFt8()
            "transfer" -> showTransfer = true
            "online" -> openUpload(selectedOnly = false)
            "sheet" -> if (!sheetSyncing) syncSheet()
            "wifi" -> showLanSync = true
            "backup" -> backupNow()
            "awards" -> openAwards()
            "history" -> openHistory()
            "station" -> nextStation()
            "nextrig" -> nextRig()
            "satellites" -> openSatellites()
            "keys" -> showKeys = true
            "commands" -> showPalette = true
            "table" -> toggleTableMode()
            "reference" -> openReference()
            MenuFn.FEATURES -> showFeatures = true
            MenuFn.DONATE -> showDonate = true
            MenuFn.SETTINGS -> openSettings()
        }
    }

    /** What a function waits for before it can work, in words; null — it is ready. */
    fun lackOf(id: String): String? = when (id) {
        "rig" -> if (catConfig.enabled || rig != null) null else tr("Появится, когда подключите трансивер (CAT)")
        "sheet" -> if (SheetSync.isScriptUrl(sheetUrl)) null else tr("Появится, когда укажете адрес Google Таблицы")
        "nextrig" -> if (rigProfiles.list.size > 1) null else tr("Появится, когда «Моих трансиверов» станет два")
        "station" -> if (stations.size > 1) null else tr("Появится, когда «Моих станций» станет две")
        else -> null
    }

    fun configureFn(id: String) {
        closeMenuSetup()
        when (id) {
            "rig" -> openSettings(page = SettingsPage.HARDWARE)
            "station" -> openSettings(stations = true)
            "nextrig" -> openSettings(page = SettingsPage.HARDWARE)
            else -> { openSettings(); settingsFocus = "Журнал связей" } // no-tr
        }
    }

    /** «Новое в этой версии», after «Что нового»: see [MenuOffer]. The new column of the table is told to everybody who updated. */
    var menuOffer by mutableStateOf(emptyList<MenuFn>()); private set
    var columnOffer by mutableStateOf(false); private set

    private fun offerNewFunctions(firstInstall: Boolean) {
        val state = prefs.text("ui_offer")
        if (firstInstall) { prefs.putText("ui_offer", MenuOffer.DONE); prefs.putText("ui_fresh", MenuOffer.DONE); return }
        menuOffer = MenuOffer.functions(false, menuLayout, simpleUi, state)
        columnOffer = MenuOffer.answered(state) < 38 && ru.r3xed.qsolog.ui.TableColumn.UPLOAD !in tableColumns
        if (menuOffer.isEmpty() && !columnOffer && MenuOffer.due(state)) prefs.putText("ui_offer", MenuOffer.DONE)
    }
    fun offerAnswered() { menuOffer = emptyList(); columnOffer = false; prefs.putText("ui_offer", MenuOffer.DONE) }
    fun offerClosed() { menuOffer = emptyList(); columnOffer = false; prefs.putText("ui_offer", MenuOffer.closed(prefs.text("ui_offer"))) }

    /** «Первые шаги» in the dashboard, closed by the user for good. */
    var firstStepsHidden by mutableStateOf(prefs.text("first_steps_hidden", "false") == "true"); private set

    fun hideFirstSteps() {
        firstStepsHidden = true
        prefs.putText("first_steps_hidden", "true")
    }

    /** "Стрелочный S-метр" in the transceiver panel. */
    var analogMeter by mutableStateOf(prefs.analogMeter); private set

    fun toggleAnalogMeter() {
        analogMeter = !analogMeter
        prefs.analogMeter = analogMeter
    }

    var compactLog by mutableStateOf(prefs.compactLog); private set

    fun toggleCompactLog() {
        compactLog = !compactLog
        prefs.compactLog = compactLog
    }

    /** «Журнал таблицей»: the log fills the window as a table; a new QSO opens as a compact card over it. */
    var tableMode by mutableStateOf(prefs.tableMode); private set

    fun toggleTableMode() {
        tableMode = !tableMode
        prefs.tableMode = tableMode
    }

    /** «Компактная карточка QSO» of the table mode; off — the card as it was before (wish 12.12.2026). */
    var compactCard by mutableStateOf(prefs.compactCard); private set

    /** The card is the blank of cells (ui/BlankCard.kt): in the table mode, over the table or in its own window. */
    val blankCard: Boolean get() = tableMode && compactCard

    fun toggleCompactCard() {
        compactCard = !compactCard
        prefs.compactCard = compactCard
    }

    /** «Отступы в таблице»: % of the letter's size around a cell's text (wish 12.12.2026). */
    var tableGap by mutableStateOf(ru.r3xed.qsolog.ui.TableGap.of(prefs.tableGap)); private set

    fun changeTableGap(percent: Int) {
        tableGap = ru.r3xed.qsolog.ui.TableGap.of(percent)
        prefs.tableGap = tableGap
    }

    var tableColumns by mutableStateOf(ru.r3xed.qsolog.ui.TableColumn.decode(prefs.tableColumns)); private set

    /** Widths the user set by dragging a header's edge (dp); the others keep TableColumn.width. */
    var tableWidths by mutableStateOf(
        prefs.text("table_widths").split(',').mapNotNull { p ->
            val (n, w) = p.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
            val c = ru.r3xed.qsolog.ui.TableColumn.entries.firstOrNull { it.name == n } ?: return@mapNotNull null
            w.toIntOrNull()?.let { c to it }
        }.toMap(),
    ); private set

    fun tableWidth(c: ru.r3xed.qsolog.ui.TableColumn): Int = tableWidths[c] ?: c.width

    /** [w] null — back to the column's own width. */
    fun changeTableWidth(c: ru.r3xed.qsolog.ui.TableColumn, w: Int?) {
        tableWidths = if (w == null) tableWidths - c else tableWidths + (c to w.coerceIn(36, 600))
        prefs.putText("table_widths", tableWidths.entries.joinToString(",") { "${it.key.name}=${it.value}" })
    }

    fun changeTableColumns(c: List<ru.r3xed.qsolog.ui.TableColumn>) {
        tableColumns = c
        prefs.tableColumns = c.joinToString(",") { it.name }
    }

    /** The column the table is sorted by and the direction: a click on a header sorts, a second click turns it round. */
    var tableSort by mutableStateOf(ru.r3xed.qsolog.ui.TableColumn.entries.firstOrNull { it.name == prefs.tableSort.removePrefix("-") } ?: ru.r3xed.qsolog.ui.TableColumn.DATE); private set
    var tableSortDesc by mutableStateOf(prefs.tableSort.startsWith("-")); private set

    fun sortTable(c: ru.r3xed.qsolog.ui.TableColumn) {
        if (tableSort == c) tableSortDesc = !tableSortDesc else { tableSort = c; tableSortDesc = c == ru.r3xed.qsolog.ui.TableColumn.DATE || c == ru.r3xed.qsolog.ui.TableColumn.NO }
        prefs.tableSort = (if (tableSortDesc) "-" else "") + tableSort.name
    }

    /** Rows grouped by this column (band, mode, date, station, country); null — no groups. */
    var tableGroup by mutableStateOf(ru.r3xed.qsolog.ui.TableColumn.entries.firstOrNull { it.name == prefs.tableGroup }); private set

    fun changeTableGroup(c: ru.r3xed.qsolog.ui.TableColumn?) {
        tableGroup = c
        prefs.tableGroup = c?.name.orEmpty()
    }

    /** "Брать данные из прошлой связи": a station worked before fills the card from the log, the callbooks are not asked. */
    var infoFromLog by mutableStateOf(prefs.infoFromLog); private set

    fun changeInfoFromLog(on: Boolean) {
        infoFromLog = on
        prefs.infoFromLog = on
    }

    /** "Только имя": the first name alone goes into the card (no patronymic, no surname). */
    var nameOnly by mutableStateOf(prefs.nameOnly); private set

    /** "Латиница": what the callbooks give goes into the card in Latin letters (see [ru.r3xed.qsolog.data.Translit]). */
    var latinLookup by mutableStateOf(prefs.latinLookup); private set

    fun changeLatinLookup(on: Boolean) {
        latinLookup = on
        prefs.latinLookup = on
    }

    fun changeNameOnly(on: Boolean) {
        nameOnly = on
        prefs.nameOnly = on
    }

    /** "Масштаб интерфейса": 100 / 85 / 70% of the usual window; ⌘+ ⌘− ⌘0 (Ctrl on Windows and Linux). */
    var uiScale by mutableStateOf(ru.r3xed.qsolog.data.UiScale.of(prefs.uiScale, ru.r3xed.qsolog.data.UiScale.DESKTOP)); private set

    fun changeUiScale(s: ru.r3xed.qsolog.data.UiScale) {
        if (s == uiScale) return
        uiScale = s
        prefs.uiScale = s.percent
    }

    // [w]: the window to scale ("card", "dx", "bandmap"; null — the main one); the wheel names the window it is over.
    private fun zoomTo(w: String?, s: ru.r3xed.qsolog.data.UiScale) = if (w != null) changeWindowScale(w, s) else changeUiScale(s)
    private fun scaleOf(w: String?) = w?.let(::windowScale) ?: uiScale
    fun zoomIn(w: String? = zoomWindow) = zoomTo(w, ru.r3xed.qsolog.data.UiScale.bigger(scaleOf(w), ru.r3xed.qsolog.data.UiScale.DESKTOP))
    fun zoomOut(w: String? = zoomWindow) = zoomTo(w, ru.r3xed.qsolog.data.UiScale.smaller(scaleOf(w), ru.r3xed.qsolog.data.UiScale.DESKTOP))
    fun zoomReset(w: String? = zoomWindow) = zoomTo(w, ru.r3xed.qsolog.data.UiScale.S100)

    /** "QTH на карте": towns by name from OpenStreetMap, in the interface's language. */
    suspend fun searchPlaces(q: String): List<ru.r3xed.qsolog.data.Place> =
        ru.r3xed.qsolog.data.Geocoder.search(q, ru.r3xed.qsolog.I18n.current.code, USER_AGENT)

    /** The town and the point picked on the map: QTH, the 6-character locator and the coordinates of the card. */
    fun setPlace(name: String, p: LatLon) {
        val f = form
        form = f.copy(
            qth = name.ifBlank { f.qth }, locator = Geo.latLonToLocator(p), lat = p.lat, lon = p.lon, infoFromQrz = false,
            adif = f.adif - HamQth.POSITION_FIELD,
        )
    }

    var themeMode by mutableStateOf(runCatching { ThemeMode.valueOf(prefs.theme.uppercase()) }.getOrDefault(ThemeMode.SYSTEM)); private set

    fun setTheme(mode: ThemeMode) {
        themeMode = mode
        prefs.theme = mode.name.lowercase()
    }

    /** The colours of "Своя" (see [ru.r3xed.qsolog.data.CustomTheme]). */
    var customTheme by mutableStateOf(ru.r3xed.qsolog.data.CustomTheme.decode(prefs.customTheme)); private set

    fun changeCustomTheme(t: ru.r3xed.qsolog.data.CustomTheme) {
        customTheme = t
        prefs.customTheme = t.encode()
    }

    /** "Контрастная обводка активного поля": a thick bright outline around the field with the cursor, in any theme. */
    var focusRing by mutableStateOf(prefs.focusRing); private set

    /** "Максимальный контраст": black on white (white on black), no grey, the outline of the field with the cursor (wish 08.12.2026). */
    var highContrast by mutableStateOf(prefs.highContrast); private set

    fun changeHighContrast(on: Boolean) {
        highContrast = on
        prefs.highContrast = on
    }

    fun changeFocusRing(on: Boolean) {
        focusRing = on
        prefs.focusRing = on
    }

    /** Result of "Проверить обновления" in the about block of the settings. */
    var update by mutableStateOf<UpdateState>(UpdateState.Idle); private set

    fun checkUpdate() {
        if (update == UpdateState.Checking) return
        update = UpdateState.Checking
        scope.launch {
            update = try {
                val r = withContext(Dispatchers.IO) { DesktopUpdates.latest() }
                if (DesktopUpdates.isNewer(r.version, APP_VERSION)) UpdateState.Available(r) else UpdateState.UpToDate
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                UpdateState.Failed(
                    if (e is java.net.UnknownHostException) tr("Нет интернета: не удаётся связаться с GitHub")
                    else tr("Не удалось проверить: %s", e.message ?: e.javaClass.simpleName)
                )
            }
        }
    }

    /** Closing the "Доступна версия" window: that version is not offered at start again. */
    fun dismissUpdate() {
        (update as? UpdateState.Available)?.let { prefs.updateDismissed = it.release.version }
        update = UpdateState.Idle
    }

    var autoUpdateCheck by mutableStateOf(prefs.autoUpdateCheck); private set

    fun changeAutoUpdateCheck(on: Boolean) {
        autoUpdateCheck = on
        prefs.autoUpdateCheck = on
    }

    /**
     * At start, when switched on: a quiet look for a newer version. Found and not closed before — the window with
     * what is new and "Обновить"; nothing found or no internet — nothing is said.
     */
    private fun checkUpdateAtStart() {
        if (!prefs.autoUpdateCheck) return
        scope.launch {
            delay(4000)
            if (update != UpdateState.Idle) return@launch
            try {
                val r = withContext(Dispatchers.IO) { DesktopUpdates.latest() }
                if (DesktopUpdates.isNewer(r.version, APP_VERSION) && r.version != prefs.updateDismissed && update == UpdateState.Idle) update = UpdateState.Available(r)
            } catch (e: Exception) {
                if (e is kotlinx.coroutines.CancellationException) throw e
            }
        }
    }

    /** Where "Назад" in the settings returns: the empty pane, or the card that sent the user there. */
    var settingsReturn = Pane.Empty; private set

    /** Leaves the first-start setup (done or "Настроить позже"); it is not shown again. */
    fun finishWelcome() {
        prefs.welcomeDone = true
        flushSettings()
        pane = Pane.Empty
    }

    /** The settings were opened from the station picker: "Мои станции" is shown open. */
    var settingsStations by mutableStateOf(false); private set

    fun openSettings(from: Pane = Pane.Empty, page: SettingsPage = SettingsPage.MAIN, stations: Boolean = false) {
        settingsStations = stations
        // A fresh visit starts at the top.
        scope.launch { settingsScroll.scrollTo(0) }
        settingsPage = page
        settingsPageDirect = page != SettingsPage.MAIN
        settingsReturn = from
        pane = Pane.Settings
    }

    /** Which settings page is open; Back (Esc) from the equipment or the callbooks returns to the main one. */
    var settingsPage by mutableStateOf(SettingsPage.MAIN)

    /** "Поиск по настройкам": what is typed, and the block a result opened (it unfolds and scrolls into view). */
    var settingsQuery by mutableStateOf("")
    var settingsFocus by mutableStateOf<String?>(null)

    fun openSettingsBlock(e: ru.r3xed.qsolog.SettingsIndex.Entry) {
        settingsQuery = ""
        settingsFocus = null
        settingsPage = e.page
        scope.launch { delay(50); settingsFocus = e.block }
    }

    /** The page was opened straight away (a long press on TRX, the menu): Back returns to where that was. */
    private var settingsPageDirect = false

    val settingsScroll = ScrollState(0)

    /** The reference (bands, Morse, spelling alphabets, calculators): opened from the log's ⋮ menu or the "Файл" menu. */
    fun openReference() {
        referenceTab = -1
        pane = Pane.Reference
    }

    fun closeReference() {
        pane = Pane.Empty
    }

    fun closeSettings() {
        if (settingsPage != SettingsPage.MAIN && !settingsPageDirect && pane == Pane.Settings) {
            settingsPage = SettingsPage.MAIN
            return
        }
        pane = settingsReturn
        settingsReturn = Pane.Empty
        // Coming back to a card after entering the QRZ.ru account: look the callsign up now.
        if (pane == Pane.Edit && form.call.length >= MIN_LOOKUP_LENGTH && (lookup as? Lookup.Failed)?.noAccount == true) retryLookup()
    }

    /** The card as it was opened, to tell whether closing it would lose something. */
    private var formOriginal: Form? = null

    val hasUnsavedChanges: Boolean
        get() = (pane == Pane.Edit || pane == Pane.Contest) && formOriginal.let { it != null && form != it }

    /** "Закрыть без сохранения?" is on screen (from ✕ or Esc). */
    var confirmClose by mutableStateOf(false)

    /** The F1 table of keys is open. */
    var showKeys by mutableStateOf(false)

    /** Closing a card with typed data asks first; an untouched one closes at once. */
    fun requestClose() {
        if (hasUnsavedChanges) confirmClose = true else closeEditor()
    }

    /** The contest card asks before closing only when something was typed there. */
    fun requestCloseContest() {
        if (contestTyped) confirmClose = true else closeEditor()
    }

    /** Records whose QRZ.ru data is being fetched again right now (spinner instead of the button). */
    var refreshing by mutableStateOf<Set<Long>>(emptySet()); private set

    var form by mutableStateOf(Form()); private set
    var history by mutableStateOf(CallHistory(0, null)); private set
    var lookup by mutableStateOf<Lookup>(Lookup.Idle); private set
    var qrzStatus by mutableStateOf<String?>(null); private set
    var qrzOk by mutableStateOf<Boolean?>(null); private set
    /** Validation message shown under the form. */
    var formError by mutableStateOf<String?>(null); private set
    /** Bumped each time a form is opened, so per-form UI state (map, expanded fields) starts fresh. */
    var editSession by mutableStateOf(0); private set

    class Message(val text: String, val undo: (() -> Unit)? = null)

    private val _messages = Channel<Message>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private var lookupJob: Job? = null
    private var saveSettingsJob: Job? = null

    /** "Что нового" is open: once after an update (not on the first install), or from the settings. */
    var showWhatsNew by mutableStateOf(false)
    var showDonate by mutableStateOf(false)

    fun closeWhatsNew() {
        showWhatsNew = false
        prefs.whatsNewSeen = APP_VERSION
    }

    init {
        // A first install has nothing new to tell: the version counts as seen.
        val firstInstall = settings.myCall.isBlank() && !prefs.welcomeDone
        if (prefs.whatsNewSeen != APP_VERSION) {
            if (firstInstall) prefs.whatsNewSeen = APP_VERSION else showWhatsNew = true
        }
        offerNewFunctions(firstInstall)
        reload()
        scope.launch { retryPendingLookups() }
        KeyMap.custom = KeyMap.decode(prefs.keymap)
        scope.launch { restartCat() }
        scope.launch { restartDigi(); restartFldigi() }
        scope.launch { remote.restart() }
        scope.launch { wifi.start() }
        scope.launch { restartCw() }
        scope.launch { launchStartApps() }
        checkUpdateAtStart()
        // First start: a short three-step setup; later, without a callsign, the settings as before.
        if (settings.myCall.isBlank()) pane = if (prefs.welcomeDone) Pane.Settings else Pane.Welcome
        scope.launch(Dispatchers.IO) { voice.cleanup(keep = db.audioFiles()) }
        scope.launch {
            val pw = withContext(Dispatchers.IO) { prefs.password() }
            if (settings.qrzPassword.isEmpty()) settings = settings.copy(qrzPassword = pw)
            // Read once even without an e-mail: the settings only save a password that has been loaded.
            val sitePw = withContext(Dispatchers.IO) { prefs.sitePassword() }
            if (settings.qrzSitePassword.isEmpty()) settings = settings.copy(qrzSitePassword = sitePw)
            val comPw = withContext(Dispatchers.IO) { prefs.comPassword() }
            if (settings.qrzComPassword.isEmpty()) settings = settings.copy(qrzComPassword = comPw)
            val hamqthPw = withContext(Dispatchers.IO) { prefs.hamqthPassword() }
            if (settings.hamqthPassword.isEmpty()) settings = settings.copy(hamqthPassword = hamqthPw)
            val comXmlPw = withContext(Dispatchers.IO) { prefs.comXmlPassword() }
            if (settings.qrzComXmlPassword.isEmpty()) settings = settings.copy(qrzComXmlPassword = comXmlPw)
            val qrzcqPw = withContext(Dispatchers.IO) { prefs.qrzcqPassword() }
            if (settings.qrzcqPassword.isEmpty()) settings = settings.copy(qrzcqPassword = qrzcqPw)
            online = withContext(Dispatchers.IO) { prefs.loadOnline() }
            loadLotwCert()
            sendHamlogQueue()
        }
        // The backup copy when due; the cluster for notifications.
        scope.launch {
            delay(3000)
            checkBackup()
            if (dxAlerts.enabled) dxShown()
        }
    }

    fun say(text: String, undo: (() -> Unit)? = null) {
        scope.launch { _messages.send(Message(text, undo)) }
    }

    // ---------- log ----------

    private var filterJob: Job? = null

    /**
     * The log after it changed: [changed] — the contacts saved or deleted, only they are read; null — the whole log.
     * One reading after another, so a longer one cannot bring back what a later one has changed.
     */
    fun reload(changed: Collection<Long>? = null) {
        scope.launch {
            readLock.withLock {
                val ids = changed?.toSet()
                if (ids == null) showLog { withContext(Dispatchers.IO) { db.all() } }
                else withContext(Dispatchers.IO) { ids.mapNotNull(db::get) }.let { rows -> showLog { ru.r3xed.qsolog.data.mergeLog(allQsos, ids, rows) } }
                total = allQsos.size
                wifi.changed()
            }
        }
    }

    /** The search and the filters over the log already read: the database is not read at every letter, an older search gives way. */
    private fun filterLog() {
        filterJob?.cancel()
        filterJob = scope.launch { showLog { allQsos } }
    }

    /** [read] as the log, and what the search, the station and the filter leave of it, worked out off the main thread. */
    private suspend fun showLog(read: suspend () -> List<Qso>) {
        val was = allQsos
        val all = read()
        while (true) {
            val q = query
            // "Станция": only the contacts made under that callsign of mine.
            val mine = stationFilter?.takeIf { stationCalls.size > 1 }
            val f = logFilter
            val found = withContext(Dispatchers.Default) {
                ru.r3xed.qsolog.data.searchQsos(all, q).filter { (mine == null || it.myCall.equals(mine, ignoreCase = true)) && (!f.active || f.matches(it)) }
            }
            // Something was typed or chosen meanwhile: the new log is shown by the new search, not the old one.
            if (q != query || f != logFilter || mine != stationFilter?.takeIf { stationCalls.size > 1 }) continue
            // A search over a log read anew (or with a row deleted) meanwhile: that reading shows it by the same search.
            if (all === was && allQsos !== was) return
            allQsos = all
            qsos = found
            return
        }
    }

    fun search(q: String) {
        query = q
        filterLog()
        searchLookupJob?.cancel()
        searchLookup = SearchLookup.Idle
        val call = q.trim().uppercase()
        if (!SEARCH_CALL.matches(call)) return
        // Typed a callsign that is not in the log: ask QRZ.ru and, if it knows it, open a new card filled in.
        searchLookupJob = scope.launch {
            delay(900) // wait until typing pauses; QRZ.ru allows one request per 3 s
            val inLog = QsoDb.search(allQsos, call)
            if (inLog.isNotEmpty() || query.trim().uppercase() != call) return@launch
            if (!hasQrzAccount) {
                searchLookup = SearchLookup.NoAccount
                return@launch
            }
            searchLookup = SearchLookup.Searching(call)
            searchLookup = try {
                val info = qrzLookup(call) { query.trim().uppercase() == call }
                if (info == null) SearchLookup.NotFound(call) else {
                    newQsoFor(call, info)
                    SearchLookup.Idle
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: QrzException) {
                SearchLookup.Failed(e.message ?: tr("Ошибка QRZ.ru"))
            } catch (e: Exception) {
                SearchLookup.Failed(networkError(e))
            }
        }
    }

    /** QRZ.ru lookup started from the log search (the callsign is not in the log). */
    var searchLookup by mutableStateOf<SearchLookup>(SearchLookup.Idle); private set
    private var searchLookupJob: Job? = null

    fun retrySearchLookup() = search(query)

    /** New card for a callsign found on QRZ.ru from the log search; the search is cleared for when the user returns. */
    private fun newQsoFor(call: String, info: QrzInfo) {
        newQso()
        form = form.copy(
            call = call, name = info.nameFor(nameOnly), qth = info.city, country = info.country,
            locator = info.locator.ifBlank { info.position?.let { Geo.latLonToLocator(it) }.orEmpty() },
            lat = info.lat, lon = info.lon, infoFromQrz = true,
            adif = withQrzExtras(form.adif, info),
        )
        // Nothing typed by the user yet: closing this card right away does not ask.
        formOriginal = form
        lookup = Lookup.Found(info)
        rememberSearch(requireNew = false)
        loadHistory(call)
        query = ""
        filterLog()
    }

    fun delete(qso: Qso) {
        selected = selected - qso.id
        // Hide the row at once, so the list never shows a record the message calls deleted.
        qsos = qsos.filter { it.id != qso.id }
        allQsos = allQsos.filter { it.id != qso.id }
        scope.launch {
            withContext(Dispatchers.IO) { db.delete(qso.id) }
            if ((pane == Pane.Edit || pane == Pane.Contest) && form.id == qso.id) pane = editReturn
            reload(listOf(qso.id))
            val t = utc(qso.timeUtc)
            // Date and time say which contact went: the log may hold several with the same callsign.
            val left = allQsos.count { it.call == qso.call }
            val tail = if (left > 0) tr(". Других связей с %s: %s", qso.call, left) else ""
            say(tr("Удалена связь с %s %s %s%s", qso.call, DATE_FMT.format(t), TIME_FMT.format(t), tail)) { restore(qso) }
        }
    }

    /** Deletes the whole log and all voice notes. The settings pane asks for confirmation first. */
    fun deleteAll() {
        scope.launch {
            val n = withContext(Dispatchers.IO) {
                val n = db.deleteAll()
                voice.deleteAll()
                n
            }
            selected = emptySet()
            reload()
            say(tr("История QSO удалена: %s записей", n))
        }
    }

    private fun restoreMany(list: List<Qso>) {
        scope.launch {
            withContext(Dispatchers.IO) { db.restoreMany(list) }
            reload()
        }
    }

    private fun restore(qso: Qso) {
        scope.launch {
            // A fresh change time: a deletion already sent to the table must not win over the undo.
            val id = withContext(Dispatchers.IO) { db.save(qso.copy(id = 0, updatedAt = System.currentTimeMillis())) }
            reload(listOf(id))
        }
    }

    // ---------- voice ----------

    /** Returns false if the microphone could not be opened. */
    fun startRecording(): Boolean {
        return try {
            voice.start()
            recordingSince = System.currentTimeMillis()
            true
        } catch (e: Exception) {
            recordingSince = null
            say(tr("Не удалось включить микрофон: %s", e.message ?: e.javaClass.simpleName))
            false
        }
    }

    /** Ends the recording and opens a new contact card with it attached. */
    fun finishRecording() {
        if (recordingSince == null) return
        recordingSince = null
        scope.launch {
            val name = withContext(Dispatchers.IO) { runCatching { voice.stop() }.getOrNull() }
            addQso(audio = name.orEmpty())
            if (name == null) say(tr("Запись слишком короткая, аудио не сохранено"))
        }
    }

    /** Recording started from the card's header (🎤): runs until ■ or "Сохранить". */
    var cardRecordingSince by mutableStateOf<Long?>(null); private set

    fun startCardRecording() {
        try {
            voice.start()
            cardRecordingSince = System.currentTimeMillis()
        } catch (e: Exception) {
            cardRecordingSince = null
            say(tr("Не удалось включить микрофон: %s", e.message ?: e.javaClass.simpleName))
        }
    }

    /** Stops the card recording and attaches it to the form. */
    fun stopCardRecording() {
        if (cardRecordingSince == null) return
        cardRecordingSince = null
        val name = runCatching { voice.stop() }.getOrNull()
        if (name == null) say(tr("Запись слишком короткая, аудио не сохранено"))
        else form = form.copy(audio = name)
    }

    /** Leaving the card without saving: the recording goes with it. */
    private fun discardCardRecording() {
        if (cardRecordingSince == null) return
        cardRecordingSince = null
        runCatching { voice.stopAndDiscard() }
    }

    // ---------- ЕРМАК / Cabrillo ----------

    /** The contest-report dialog is open: for [ContestTarget.only] records, or the whole log when null. */
    var contestTarget by mutableStateOf<ContestTarget?>(null); private set

    /** Header and choices from the dialog, waiting for the file picker. */
    private var pendingContest: Pair<Cabrillo.Header, PendingExport>? = null

    fun openContestExport(selectedOnly: Boolean) {
        contestTarget = ContestTarget(if (selectedOnly) selected else null)
    }

    fun closeContestExport() {
        contestTarget = null
    }

    /** Values the dialog starts with: last format and contest, RDA from "Мой район", operator from the station. */
    fun contestDefaults(): Cabrillo.Header = Cabrillo.Header(
        format = runCatching { Cabrillo.Format.valueOf(prefs.contestFormat) }.getOrDefault(Cabrillo.Format.ERMAK),
        contest = activeContest?.code?.ifBlank { null } ?: prefs.contestCode,
        callsign = settings.myCall,
        categoryOperator = prefs.contestOperator,
        location = settings.station["MY_CNTY"].orEmpty().replace("-", "").uppercase(),
        operators = settings.station["OPERATOR"].orEmpty(),
        createdBy = "QSO-LOG $APP_VERSION",
        categoryPower = Cabrillo.powerCategory(settings.power),
        gridLocator = settings.myLocator,
        name = settings.station["MY_NAME"].orEmpty(),
        address = listOf(settings.station["MY_STREET"], settings.station["MY_CITY"], settings.station["MY_COUNTRY"])
            .mapNotNull { it?.trim()?.ifBlank { null } }.joinToString("\n"),
    ).withExtras(prefs.contestExtras)

    /** Remembers the dialog's choice and returns the file name to offer. */
    /** Contests of the book with contacts among [only] (or the whole log), and how many: the report can take one of them. */
    fun contestsInLog(only: Set<Long>?): List<Pair<Contest, Int>> = contestBook.all().map { c ->
        c to allQsos.count { (only == null || it.id in only) && it.adif[Contest.REF] == c.id }
    }.filter { it.second > 0 }

    /** The contest the report dialog starts with: the active one when it has contacts. */
    fun contestReportDefault(only: Set<Long>?): String? = activeContest?.id?.takeIf { id -> contestsInLog(only).any { it.first.id == id } }

    /** Contacts entered in contest mode among [only] (or the whole log): the report dialog then offers to take only them. */
    fun hasContestQsos(only: Set<Long>?): Boolean = allQsos.any { (only == null || it.id in only) && ContestMode.isContest(it.adif) }

    /** Remembers the dialog's choice and returns the file name to offer. */
    fun prepareContest(h: Cabrillo.Header, onlyNew: Boolean, mark: Boolean, contestOnly: Boolean, contestRef: String? = null): String {
        prefs.contestFormat = h.format.name
        prefs.contestCode = h.contest
        prefs.contestOperator = h.categoryOperator
        prefs.contestExtras = h.extras()
        pendingContest = h to PendingExport(ExportFormat.CONTEST, contestTarget?.only, onlyNew, mark, contestOnly, contestRef.takeIf { contestOnly })
        contestTarget = null
        val code = h.contest.uppercase().ifBlank { "LOG" }.replace('/', '-')
        return "${h.callsign.ifBlank { "log" }.replace('/', '-')}_$code.${h.format.extension}"
    }

    /** The save dialog was cancelled: forget the chosen header. */
    fun cancelContest() {
        pendingContest = null
    }

    fun exportContest(file: File) {
        val (h, p) = pendingContest ?: return
        pendingContest = null
        writeExport(p, file, h.format.title) { list, out -> out.write(Cabrillo.export(list, h).toByteArray(Cabrillo.charset(h.format))) }
    }

    // ---------- export marks: ADIF, CSV, ЕРМАК / Cabrillo ----------

    /** The ADIF / CSV export dialog is open: for [ExportTarget.only] records picked in the log, or the whole log when null. */
    var exportTarget by mutableStateOf<ExportTarget?>(null); private set

    /** Choices of an export dialog, waiting for the file picker. */
    class PendingExport(
        val format: ExportFormat, val only: Set<Long>?, val onlyNew: Boolean, val mark: Boolean, val contestOnly: Boolean = false,
        /** Only the contacts of this contest from the book. */
        val contestRef: String? = null,
    )

    private var pendingExport: PendingExport? = null

    /** Encoding of ADIF files: UTF-8 by default; Windows-1251 for LogHX and UR5EQF. Remembered between exports. */
    var adifUtf8 by mutableStateOf(prefs.adifUtf8); private set

    fun chooseAdifUtf8(utf8: Boolean) {
        adifUtf8 = utf8
        prefs.adifUtf8 = utf8
    }

    fun openExport(format: ExportFormat, selectedOnly: Boolean) {
        if (format == ExportFormat.CONTEST) openContestExport(selectedOnly)
        else exportTarget = ExportTarget(format, if (selectedOnly) selected else null)
    }

    fun closeExport() {
        exportTarget = null
    }

    /**
     * The contacts an export takes: the picked ones or the whole log, without those already exported to [format] when
     * [onlyNew], and only those entered in contest mode when [contestOnly].
     */
    fun exportCandidates(format: ExportFormat, only: Set<Long>?, onlyNew: Boolean, contestOnly: Boolean = false, contestRef: String? = null): List<Qso> =
        allQsos.filter { takes(it, only, onlyNew, format, contestOnly, contestRef.takeIf { contestOnly }) }

    private fun takes(q: Qso, only: Set<Long>?, onlyNew: Boolean, format: ExportFormat, contestOnly: Boolean, contestRef: String? = null) =
        (only == null || q.id in only) && (!onlyNew || !format.isExported(q.adif)) && (!contestOnly || ContestMode.isContest(q.adif)) &&
            (contestRef == null || q.adif[Contest.REF] == contestRef)

    /** Remembers the dialog's choice and returns the format and the file name to offer in the save dialog. */
    fun prepareExport(onlyNew: Boolean, mark: Boolean): Pair<ExportFormat, String>? {
        val t = exportTarget ?: return null
        pendingExport = PendingExport(t.format, t.only, onlyNew, mark)
        exportTarget = null
        val call = settings.myCall
        return t.format to when (t.format) {
            ExportFormat.CSV -> ExportFormat.fileName(call, "csv")
            else -> ExportFormat.fileName(call, "adi")
        }
    }

    /** Saves the ADIF or CSV file chosen after [prepareExport]; null (the save dialog was cancelled) drops the choice. */
    fun exportFile(file: File?) {
        val p = pendingExport ?: return
        pendingExport = null
        if (file == null) return
        writeExport(p, file, p.format.title) { list, out ->
            if (p.format == ExportFormat.CSV) Csv.export(list, out)
            else Adif.export(list, out, if (adifUtf8) Charsets.UTF_8 else Adif.WINDOWS_1251, program = "QSO-LOG", version = APP_VERSION)
        }
    }

    /** "Сохранить ADIF для RDA": only the contacts that count for the award, with the districts' present codes. */
    fun exportRda() {
        val d = java.awt.FileDialog(null as java.awt.Frame?, tr("Сохранить ADIF для RDA"), java.awt.FileDialog.SAVE)
        d.file = "rda.adi"
        FileDirs.show(d)
        val name = d.file ?: return
        val file = File(d.directory, if (name.contains('.')) name else "$name.adi")
        scope.launch {
            val msg = try {
                val n = withContext(Dispatchers.IO) {
                    val list = ru.r3xed.qsolog.data.Rda.forExport(db.all())
                    file.outputStream().use { Adif.export(list, it, Charsets.UTF_8, program = "QSO-LOG", version = APP_VERSION) }
                    list.size
                }
                tr("Экспортировано в %s: %s", "ADIF (RDA)", n)
            } catch (e: Exception) {
                tr("Не удалось сохранить файл: %s", e.message)
            }
            say(msg)
        }
    }

    /** Writes the export, then (if asked) marks the exported contacts with the date and time. */
    private fun writeExport(p: PendingExport, file: File, title: String, write: (List<Qso>, java.io.OutputStream) -> Unit) {
        if (p.only != null) clearSelection()
        scope.launch {
            val msg = try {
                val count = withContext(Dispatchers.IO) {
                    val list = db.all().filter { takes(it, p.only, p.onlyNew, p.format, p.contestOnly, p.contestRef) }
                    file.outputStream().use { write(list, it) }
                    if (p.mark) list.forEach { db.save(p.format.mark(it)) }
                    list.size
                }
                reload()
                tr("Экспортировано в %s: %s, файл %s", title, count, file.name) + if (p.mark && count > 0) tr(", отметка поставлена") else ""
            } catch (e: Exception) {
                tr("Не удалось сохранить файл: %s", e.message)
            }
            say(msg)
        }
    }

    /** Takes the [format] export mark off the open card (saved with the card), so the next "only new" export takes it. */
    fun clearExportMark(format: ExportFormat) {
        form = form.copy(adif = format.unmarkFields(form.adif))
    }

    fun importContest(file: File) {
        scope.launch {
            val msg = try {
                val (added, dup, r) = withContext(Dispatchers.IO) {
                    val r = file.inputStream().use { Cabrillo.import(it) }
                    val rows = r.rows.map { it.withDistance(settings.myPosition) }
                    val added = db.insertAll(rows)
                    Triple(added, rows.size - added, r)
                }
                buildString {
                    append(tr("Импортировано из отчёта"))
                    if (r.contest.isNotBlank()) append(" ${r.contest}")
                    append(": $added")
                    if (dup > 0) append(tr(", повторов пропущено: %s", dup))
                    if (r.skipped > 0) append(tr(", строк с ошибками: %s", r.skipped))
                }
            } catch (e: Exception) {
                tr("Не удалось прочитать файл: %s", e.message)
            }
            reload()
            say(msg)
        }
    }

    // ---------- form ----------

    fun openMap() {
        clearSelection()
        pane = Pane.Map
    }

    /** Dashboard parameters, kept while the app runs. */
    var dashFilter by mutableStateOf(StatFilter()); private set
    var dashBucket by mutableStateOf(StatBucket.AUTO); private set

    fun changeDashFilter(f: StatFilter) {
        dashFilter = f
    }

    fun changeDashBucket(b: StatBucket) {
        dashBucket = b
    }

    fun openDashboard() {
        clearSelection()
        pane = Pane.Dashboard
    }

    /** Closes the card without saving; a voice note recorded for an unsaved contact is deleted. */
    fun closeEditor() {
        rememberSearch()
        lookupJob?.cancel() // a lookup for another card must not land in this one
        discardCardRecording()
        contestDraft = null
        val f = form
        if (f.isNew) {
            if (f.audio.isNotBlank()) voice.delete(f.audio)
            if (f.removedAudio.isNotBlank()) voice.delete(f.removedAudio)
        }
        pane = editReturn
        returnToNewCard(f.isNew)
    }

    /**
     * "Новый QSO". When the log search has narrowed down to one station (or the query is exactly its callsign),
     * the card opens for that station: its data from the last contact, then refreshed from QRZ.ru.
     */
    fun addQso(audio: String = "") {
        if (contestMode) return newContestQso(audio)
        val last = searchedStation()
        if (last == null) newQso(audio) else newQsoFromLog(last, audio)
    }

    /** The search has narrowed the log to one station: its contacts, for the "worked on these bands" line. */
    fun searchedHistory(): CallHistory? {
        val call = searchedStation()?.call ?: return null
        return CallHistory.of(allQsos.filter { it.call == call }.sortedByDescending { it.timeUtc })
    }

    private fun searchedStation(): Qso? {
        if (query.isBlank()) return null
        val q = query.trim().uppercase()
        val calls = qsos.map { it.call }.distinct()
        val call = calls.firstOrNull { it == q } ?: calls.singleOrNull() ?: return null
        return allQsos.filter { it.call == call }.maxByOrNull { it.timeUtc }
    }

    /** The card was filled from the log: a fresh QRZ.ru answer updates it, HamQTH's rough region must not replace it. */
    private var cardFromLog = false

    private fun newQsoFromLog(last: Qso, audio: String) {
        newQso(audio)
        form = form.copy(
            call = last.call, name = last.name, qth = last.qth, country = last.country, locator = last.locator,
            lat = last.lat, lon = last.lon, infoFromQrz = true,
            // What else is known about the station: region, zones, QSL via… (and the "≈ region" mark if it was approximate).
            adif = form.adif + last.adif.filterKeys { it in AdifLabels.THEM || it == HamQth.POSITION_FIELD },
        )
        formOriginal = form
        cardFromLog = true
        loadHistory(last.call)
        query = ""
        filterLog()
        // Without an account there is nothing to update: the card keeps what the log had.
        if (hasQrzAccount) lookupJob = scope.launch { runLookup(last.call) }
    }

    fun newQso(audio: String = "") {
        callRest = ""
        lookupJob?.cancel() // a lookup for another card must not land in this one
        if (pane == Pane.Edit && form.isNew) closeEditor()
        cardFromLog = false
        val now = LocalDateTime.now(ZoneOffset.UTC)
        // Mode, band and frequency of the most recent contact in the log: usually the next one is on the same.
        // An empty log falls back to what the last saved card had.
        val latest = allQsos.maxByOrNull { it.timeUtc }
        // Only one mode or band switched on in the settings: that one, whatever the last contact had.
        val onlyMode = MODES.filter { it in enabledModes }.singleOrNull()
        val onlyBand = BANDS.filter { it in enabledBands }.singleOrNull()
        val mode = onlyMode ?: latest?.mode?.ifBlank { null } ?: prefs.lastMode
        val band = latest?.band?.ifBlank { null } ?: prefs.lastBand
        val freq = if (latest != null) latest.freqMhz else prefs.lastFreq
        form = Form(
            date = DATE_FMT.format(now),
            time = TIME_FMT.format(now),
            band = onlyBand ?: band,
            mode = mode,
            // The last frequency belongs to another band than the only one allowed: leave it empty.
            freq = if (onlyBand == null || onlyBand == band) freq else "",
            rstSent = defaultRst(mode),
            rstRcvd = defaultRst(mode),
            power = settings.power.ifBlank { prefs.lastPower },
            audio = audio,
            // "Моя станция" comes from the settings; each record then keeps its own copy.
            myCall = settings.myCall,
            myLocator = settings.myLocator,
            adif = settings.station + (activation?.fields() ?: emptyMap()),
        )
        formOriginal = form
        history = CallHistory(0, null)
        lookup = Lookup.Idle
        formError = null
        editSession++
        editReturn = Pane.Empty
        pane = Pane.Edit
        catFollowNewCard()
    }

    fun edit(qso: Qso, from: Pane = Pane.Empty) {
        callRest = ""
        openedByKeys = false
        cardHasFocus = false // the new card has no field in use until one takes the cursor
        catWrote = null // a saved contact keeps its frequency and mode
        lookupJob?.cancel() // a lookup for another card must not land in this one
        if (pane == Pane.Edit && form.isNew) closeEditor()
        cardFromLog = false
        val t = utc(qso.timeUtc)
        form = Form(
            id = qso.id, call = qso.call,
            date = DATE_FMT.format(t), time = TIME_FMT.format(t),
            band = qso.band, mode = qso.mode, freq = qso.freqMhz,
            rstSent = qso.rstSent, rstRcvd = qso.rstRcvd,
            name = qso.name, qth = qso.qth, country = qso.country, locator = qso.locator,
            lat = qso.lat, lon = qso.lon, power = qso.power,
            qslSent = qso.qslSent, qslRcvd = qso.qslRcvd, comment = qso.comment,
            audio = qso.audio,
            myCall = qso.myCall, myLocator = qso.myLocator,
            adif = qso.adif - AdifLabels.TIME_OFF,
            dateOff = Adif.displayDate(qso.adif["QSO_DATE_OFF"]),
            timeOff = Adif.displayTime(qso.adif["TIME_OFF"]),
            bandRxFollows = qso.adif["BAND_RX"].let { it.isNullOrBlank() || it.equals(qso.band, ignoreCase = true) },
            freqRxFollows = qso.adif["FREQ_RX"].let { it.isNullOrBlank() || it.toDoubleOrNull() == qso.freqMhz.toDoubleOrNull() },
            timeOffFollows = qso.adif["TIME_OFF"].isNullOrBlank() ||
                (Adif.displayDate(qso.adif["QSO_DATE_OFF"]) == DATE_FMT.format(t) && Adif.displayTime(qso.adif["TIME_OFF"]) == TIME_FMT.format(t)),
            pendingLookup = qso.pendingLookup,
            distanceKm = qso.distanceKm, bearing = qso.bearing,
            createdAt = qso.createdAt,
        )
        formOriginal = form
        lookup = Lookup.Idle
        formError = null
        editSession++
        loadHistory(qso.call)
        editReturn = if (from == Pane.Map) Pane.Map else Pane.Empty
        // In contest mode a contest contact opens in the contest card, where "назад / вперёд" go through the others.
        pane = if (contestMode && ContestMode.isContest(qso.adif)) Pane.Contest else Pane.Edit
    }

    fun setBand(band: String) {
        form = form.copy(band = band)
        if (controlsRig()) {
            rigBand(band)?.let { form = form.copy(freq = CatFormat.mhz(it)) }
            catTrackCard()
        }
    }

    fun setAdif(key: String, value: String) {
        form = form.copy(adif = form.adif + (key to value))
    }

    /** Detaches the voice note. The file itself goes when the card is saved, so closing without saving keeps it. */
    fun removeAudio() {
        val f = form
        if (f.audio.isBlank()) return
        form = f.copy(audio = "", removedAudio = f.audio)
        say(tr("Аудиозапись удалена")) {
            if (form.audio.isBlank() && form.removedAudio == f.audio) form = form.copy(audio = f.audio, removedAudio = "")
        }
    }

    /** The station a record was made from: its own locator, or the one from the settings. */
    fun myPositionFor(f: Form): LatLon? = Geo.locatorToLatLon(f.myLocator) ?: settings.myPosition

    fun update(f: Form) {
        form = f
    }

    fun setNow() {
        val now = LocalDateTime.now(ZoneOffset.UTC)
        form = form.copy(date = DATE_FMT.format(now), time = TIME_FMT.format(now))
    }

    fun setMode(mode: String) {
        form = withMode(form, mode)
        if (controlsRig()) {
            rigMode(mode)?.let { hz -> form = form.copy(freq = CatFormat.mhz(hz), band = bandForFreq(hz / 1e6) ?: form.band) }
            catTrackCard()
        }
    }

    private fun withMode(f: Form, mode: String): Form {
        // Swap the default report only if the user has not typed their own.
        val oldDefault = defaultRst(f.mode)
        return f.copy(
            mode = mode,
            rstSent = if (f.rstSent.isBlank() || f.rstSent == oldDefault) defaultRst(mode) else f.rstSent,
            rstRcvd = if (f.rstRcvd.isBlank() || f.rstRcvd == oldDefault) defaultRst(mode) else f.rstRcvd,
        )
    }

    fun setFreq(freq: String) {
        // "14195" works too: taken as kHz (see freqMhz), stored as MHz on saving.
        val band = freqMhz(freq)?.let { bandForFreq(it) }
        form = form.copy(freq = freq, band = band ?: form.band)
    }

    fun setLocator(loc: String) {
        form = form.copy(locator = loc, lat = null, lon = null, infoFromQrz = false, adif = form.adif - HamQth.POSITION_FIELD)
    }

    /**
     * «Очередь позывных»: what follows the callsign in its field ([CallQueue]). Shown in the field after the card's callsign;
     * saving the card opens the next one with it.
     */
    var callRest by mutableStateOf(""); private set
    val callField: String get() = form.call + callRest
    /** The waiting callsigns of the card just saved: the next card takes them once the saving is done. */
    private var queuedNext = ""

    /** The callsign field typed: the card's callsign and the queue after it. */
    fun setCallField(raw: String) {
        val (call, rest) = ru.r3xed.qsolog.data.CallQueue.split(raw)
        callRest = rest
        setCall(call)
    }

    /** After a saved new contact: the next card with the waiting callsigns — the card already opened, or a new one. */
    private fun openQueued(saved: Form) {
        val next = queuedNext
        queuedNext = ""
        if (next.isBlank()) return
        val open = ((pane == Pane.Edit || pane == Pane.Contest)) && form.isNew && form.call.isBlank()
        if (!open) {
            addQso()
            if (!contestMode) {
                form = form.copy(band = saved.band, mode = saved.mode, freq = normalizeFreq(saved.freq), rstSent = defaultRst(saved.mode), rstRcvd = defaultRst(saved.mode))
                formOriginal = form
            }
        }
        setCallField(next)
    }

    fun setCall(raw: String) {
        // Latin letters whatever the layout (ЙЦУКЕН → QWERTY); Ё wipes the callsign (KeyAction.CLEAR_CALL), its letter is dropped.
        val call = ru.r3xed.qsolog.data.Callsign.typed(raw)
        if (formError == tr("Введите позывной")) formError = null
        val f = form
        if (call != f.call) cardFromLog = false
        callHz = if (call.isBlank()) null else catRig?.freqHz
        form = if (f.infoFromQrz || (f.name.isBlank() && f.qth.isBlank() && locatorFree(f))) {
            f.copy(call = call, name = "", qth = "", country = "", locator = "", lat = null, lon = null, infoFromQrz = false, adif = f.adif - HISTORY_FIELDS)
        } else f.copy(call = call)
        // VHF contest: the station's locator from its earlier contact (the previous tour), shown at once.
        if (pane == Pane.Contest && ContestMode.hasGrids(form.adif) && form.isNew && locatorFree(form)) {
            val loc = ContestMode.previousLocator(call, allQsos, form.adif[Contest.REF])
            pinnedLocator = loc?.let { call to it }
            if (loc != null) form = form.copy(locator = loc, lat = null, lon = null, adif = form.adif - HamQth.POSITION_FIELD)
        }
        loadHistory(call)
        lookupJob?.cancel()
        // A station worked before: its earlier contact fills the card at once, no callbook is asked.
        if (call.length >= 3 && fillFromLog(call)) return
        // Searching starts from the 4th character: shorter prefixes only waste the QRZ.ru request limit.
        if (call.length < MIN_LOOKUP_LENGTH) {
            lookup = Lookup.Idle
            return
        }
        lookupJob = scope.launch {
            delay(900) // wait until typing pauses; QRZ.ru allows one request per 3 s
            runLookup(call)
        }
    }

    fun retryLookup() {
        lookupJob?.cancel()
        lookupJob = scope.launch { runLookup(form.call, books = true) }
    }

    /**
     * QRZ.ru first (full data: name, QTH, locator). Without an account, when it does not know the callsign or fails,
     * HamQTH's free prefix search fills country, region, zones and an approximate position, if switched on.
     */
    private suspend fun runLookup(call: String, books: Boolean = false) {
        // "Брать данные из прошлой связи": the log answers for a station worked before; "Из справочников" asks the books.
        if (!books && fillFromLog(call)) return
        lookupOnce(call)
        keepPinnedLocator(call)
        // Whatever was found goes to the search history: a cache to look at and to fill a card offline, never a contact.
        if (form.call == call) rememberSearch(requireNew = false)
    }

    /** The latest earlier contact with exactly this callsign that has a name, QTH or locator; null when there is none. */
    private fun previousContact(call: String): Qso? = allQsos
        .filter { it.call == call && it.id != form.id && (it.name.isNotBlank() || it.qth.isNotBlank() || it.locator.isNotBlank()) }
        .maxByOrNull { it.timeUtc }

    /**
     * "Брать данные из прошлой связи": fills the card from [previousContact] and says so in [lookup]. False when the
     * option is off, the station was not worked before, or the card holds what was typed by hand.
     */
    private fun fillFromLog(call: String): Boolean {
        if (!infoFromLog) return false
        val last = previousContact(call) ?: return false
        val f = form
        if (f.call != call || !(f.infoFromQrz || (f.name.isBlank() && f.qth.isBlank() && locatorFree(f)))) return false
        form = f.copy(
            name = last.name, qth = last.qth, country = last.country, locator = last.locator,
            lat = last.lat, lon = last.lon, infoFromQrz = true,
            // Region, zones, QSL via… of that contact (and the "≈ region" mark if it was approximate).
            adif = f.adif - HISTORY_FIELDS + last.adif.filterKeys { it in AdifLabels.THEM || it == HamQth.POSITION_FIELD },
        )
        // A later "Из справочников" merges the answer over these values instead of replacing them.
        cardFromLog = true
        keepPinnedLocator(call)
        lookup = Lookup.FromLog(last)
        return true
    }

    /** HamQTH's prefix answer for a callsign, asked beside the callbooks: ready when none of them knows the station. */
    private var dxccAhead: Pair<String, kotlinx.coroutines.Deferred<ru.r3xed.qsolog.data.DxccInfo?>>? = null

    private suspend fun lookupOnce(call: String) = kotlinx.coroutines.coroutineScope {
        dxccAhead = if (!hamqthEnabled || cardFromLog) null else call to async(Dispatchers.IO) {
            try {
                HamQth.dxcc(call)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
        }
        try {
            lookupFromBooks(call)
        } finally {
            dxccAhead?.second?.cancel()
            dxccAhead = null
        }
    }

    private suspend fun lookupFromBooks(call: String) {
        lookup = Lookup.Loading
        if (!hasQrzAccount) {
            lookup = historyFallback(call, problem = null) ?: hamqthFallback(call, qrzProblem = null)
                ?: Lookup.Failed(tr("Укажите учётную запись QRZ.ru в настройках"), noAccount = true)
            return
        }
        lookup = try {
            val info = qrzLookup(call) { form.call == call }
            if (info == null) hamqthFallback(call, qrzProblem = null) ?: Lookup.NotFound else {
                val f = form
                if (f.call == call && cardFromLog) {
                    // Filled from the log: QRZ.ru's values win, but what it leaves blank keeps the log's.
                    val pos = info.position
                    form = f.copy(
                        name = info.nameFor(nameOnly).ifBlank { f.name }, qth = info.city.ifBlank { f.qth }, country = info.country.ifBlank { f.country },
                        locator = info.locator.ifBlank { pos?.let { Geo.latLonToLocator(it) } ?: f.locator },
                        lat = if (pos != null) info.lat else f.lat, lon = if (pos != null) info.lon else f.lon,
                        adif = withQrzExtras(if (pos != null || info.locator.isNotBlank()) f.adif - HamQth.POSITION_FIELD else f.adif, info),
                    )
                } else if (f.call == call && (f.infoFromQrz || (f.name.isBlank() && f.qth.isBlank() && locatorFree(f)))) {
                    form = f.copy(
                        name = info.nameFor(nameOnly), qth = info.city, country = info.country,
                        locator = info.locator.ifBlank { info.position?.let { Geo.latLonToLocator(it) }.orEmpty() },
                        lat = info.lat, lon = info.lon, infoFromQrz = true,
                        // Region, RDA and zones are the found station's: none stay from the callsign typed before.
                        adif = withQrzExtras(f.adif - HISTORY_FIELDS, info),
                    )
                }
                Lookup.Found(info)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: QrzException) {
            val msg = e.message ?: tr("Ошибка QRZ.ru")
            historyFallback(call, msg) ?: hamqthFallback(call, qrzProblem = msg) ?: Lookup.Failed(msg)
        } catch (e: Exception) {
            val msg = networkError(e)
            historyFallback(call, msg) ?: hamqthFallback(call, qrzProblem = msg) ?: Lookup.Failed(msg)
        }
    }

    /** HamQTH prefix search into the card; null when switched off, unknown or unreachable. */
    private suspend fun hamqthFallback(call: String, qrzProblem: String?): Lookup? {
        if (!hamqthEnabled || cardFromLog) return null
        val ahead = dxccAhead?.takeIf { it.first == call }?.second
        val d = try {
            (if (ahead != null) ahead.await() else withContext(Dispatchers.IO) { HamQth.dxcc(call) }) ?: return null
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        }
        val f = form
        if (f.call == call && (f.infoFromQrz || (f.name.isBlank() && f.qth.isBlank() && locatorFree(f)))) {
            // Zones and DXCC go to their ADIF fields unless the card already has them.
            val extra = mapOf("CQZ" to d.cqZone, "ITUZ" to d.ituZone, "DXCC" to d.dxcc, "CONT" to d.continent)
                .filter { (k, v) -> v.isNotBlank() && f.adif[k].isNullOrBlank() }
            form = f.copy(
                name = "", qth = d.region, country = d.country, locator = "",
                lat = d.lat, lon = d.lon, infoFromQrz = true,
                adif = f.adif + extra + if (d.position != null) mapOf(HamQth.POSITION_FIELD to HamQth.POSITION_REGION) else emptyMap(),
            )
        }
        return Lookup.Approx(d, qrzProblem)
    }

    private fun networkError(e: Exception) = when (e) {
        is java.net.UnknownHostException -> tr("Нет интернета: не удаётся найти api.qrz.ru")
        is java.net.SocketTimeoutException -> tr("QRZ.ru не ответил вовремя")
        is javax.net.ssl.SSLException -> tr("Ошибка защищённого соединения: %s", e.message)
        else -> tr("Нет связи с QRZ.ru: %s %s", e.javaClass.simpleName, e.message.orEmpty()).trim()
    }

    /** The callsign of the card against the log: a repeat on this band and mode, this band only, or a new band. */
    val dupe: ru.r3xed.qsolog.data.Dupe
        get() = if (form.call.length < 3) ru.r3xed.qsolog.data.Dupe.NEW else history.dupe(form.band, form.mode)

    private fun loadHistory(call: String) {
        val id = form.id
        scope.launch {
            history = if (call.length < 3) CallHistory(0, null)
            else withContext(Dispatchers.IO) { db.history(call, excludeId = id) }
        }
    }

    /** Returns the error shown under the form, or null when saved. */
    fun trySave(): String? {
        formError = save()
        return formError
    }

    /** Retries the QRZ.ru lookup for a contact saved offline; fills only fields that are still empty. */
    fun refreshLookup(qso: Qso) {
        if (qso.id in refreshing) return
        refreshing = refreshing + qso.id
        scope.launch {
            val msg = try {
                fillFromQrz(qso)
            } finally {
                refreshing = refreshing - qso.id
            }
            reload()
            say(msg)
        }
    }

    /** Fills the saved contact's empty fields from QRZ.ru; returns what to tell the user. */
    private suspend fun fillFromQrz(qso: Qso, outcome: (Boolean?) -> Unit = {}): String = try {
        val info = qrzLookup(qso.call)
        if (info == null) {
            withContext(Dispatchers.IO) { db.save(qso.copy(pendingLookup = false)) }
            outcome(false)
            tr("На QRZ.ru позывного %s нет", qso.call)
        } else {
            val pos = info.position
            // A region-centre position from HamQTH gives way to the station's own one.
            val approx = qso.approxPosition && pos != null
            val lat = if (approx) pos!!.lat else qso.lat ?: pos?.lat
            val lon = if (approx) pos!!.lon else qso.lon ?: pos?.lon
            val me = Geo.locatorToLatLon(qso.myLocator) ?: settings.myPosition
            val them = if (lat != null && lon != null) LatLon(lat, lon) else null
            val updated = qso.copy(
                name = qso.name.ifBlank { info.nameFor(nameOnly) },
                qth = if (approx) info.city.ifBlank { qso.qth } else qso.qth.ifBlank { info.city },
                country = qso.country.ifBlank { info.country },
                locator = qso.locator.ifBlank { info.locator.ifBlank { pos?.let { Geo.latLonToLocator(it) }.orEmpty() } },
                lat = lat, lon = lon,
                distanceKm = (if (approx) null else qso.distanceKm) ?: if (me != null && them != null) Geo.distanceKm(me, them) else null,
                bearing = (if (approx) null else qso.bearing) ?: if (me != null && them != null) Geo.bearing(me, them) else null,
                adif = withQrzExtras(if (approx) qso.adif - HamQth.POSITION_FIELD else qso.adif, info),
                pendingLookup = false,
                updatedAt = System.currentTimeMillis(),
            )
            withContext(Dispatchers.IO) { db.save(updated) }
            outcome(true)
            tr("Данные %s получены с QRZ.ru", qso.call)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: QrzException) {
        outcome(null)
        e.message ?: tr("Ошибка QRZ.ru")
    } catch (e: Exception) {
        outcome(null)
        networkError(e)
    }

    /**
     * Contacts saved while the callbooks did not answer are looked up again by themselves every few minutes, so they
     * get the name and QTH once the internet is back; the first failure waits for the next round.
     */
    private suspend fun retryPendingLookups() {
        while (true) {
            delay(RETRY_LOOKUP_MS)
            if (!hasQrzAccount) continue
            val pending = allQsos.filter { it.pendingLookup && it.id !in refreshing }
            var done = 0
            for (q in pending) {
                var ok: Boolean? = false
                refreshing = refreshing + q.id
                try { fillFromQrz(q) { ok = it } } finally { refreshing = refreshing - q.id }
                if (ok == null) break
                done++
                delay(FILL_PAUSE_MS)
            }
            if (done > 0) {
                reload()
                say(tr("Данные корреспондентов получены для связей: %s", done))
            }
        }
    }

    /** Returns an error message, or null when saved. [quiet]: no "Связь записана" message (the contest card says it in its own line). */
    private fun save(quiet: Boolean = false): String? {
        stopCardRecording()
        val f0 = form
        val orig = formOriginal
        // "Время связи: при сохранении": a new card whose time the user did not touch takes the moment of saving.
        val f1 = if (f0.isNew && timeOnSave && orig != null && f0.date == orig.date && f0.time == orig.time) {
            val now = LocalDateTime.now(ZoneOffset.UTC)
            f0.copy(date = DATE_FMT.format(now), time = TIME_FMT.format(now))
        } else f0
        // Digits typed without the dots and the colon (1411, 931) are completed: 14.11 of this year, 09:31.
        val today = LocalDate.now(ZoneOffset.UTC)
        val f = f1.copy(
            date = ru.r3xed.qsolog.data.DateTimeInput.finishDate(f1.date.trim(), today),
            time = ru.r3xed.qsolog.data.DateTimeInput.finishTime(f1.time.trim()),
        )
        if (f.call.length < 3) return tr("Введите позывной")
        // The queue goes with a new contact only; an edited one drops it.
        queuedNext = if (f.isNew) ru.r3xed.qsolog.data.CallQueue.next(callRest) else ""
        callRest = ""
        val date = try { LocalDate.parse(f.date.trim(), DATE_FMT) } catch (e: Exception) { return tr("Дата в формате ДД.ММ.ГГГГ") }
        val time = try { LocalTime.parse(f.time.trim(), TIME_FMT) } catch (e: Exception) { return tr("Время в формате ЧЧ:ММ") }
        val ts = LocalDateTime.of(date, time).toInstant(ZoneOffset.UTC).toEpochMilli()
        val freq = normalizeFreq(f.freq)
        // Receive band/frequency and end time repeat the main fields; kept in sync unless an imported log had its own.
        val derived = mutableMapOf<String, String>()
        if (f.bandRxFollows) derived["BAND_RX"] = f.band
        if (f.freqRxFollows) derived["FREQ_RX"] = freq
        derived["QSO_DATE_OFF"] = Adif.adifDate(if (f.timeOffFollows) f.date else f.dateOff).orEmpty()
        derived["TIME_OFF"] = Adif.adifTime(if (f.timeOffFollows) f.time else f.timeOff).orEmpty()
        // The record's own station, so editing an imported contact keeps its QTH (and does not take today's settings).
        val me = myPositionFor(f)
        val them = f.position
        val qso = Qso(
            id = f.id, call = f.call, timeUtc = ts,
            band = f.band, mode = f.mode, freqMhz = freq,
            rstSent = f.rstSent, rstRcvd = f.rstRcvd,
            name = f.name.trim(), qth = f.qth.trim(), country = f.country.trim(), locator = f.locator.trim(),
            lat = them?.lat, lon = them?.lon,
            // Without both positions keep the distance that came with an imported log.
            distanceKm = if (me != null && them != null) Geo.distanceKm(me, them) else f.distanceKm,
            bearing = if (me != null && them != null) Geo.bearing(me, them) else f.bearing,
            power = f.power.trim(), qslSent = f.qslSent, qslRcvd = f.qslRcvd, comment = f.comment.trim(),
            myCall = f.myCall.trim().uppercase(), myLocator = f.myLocator.trim(),
            audio = f.audio,
            adif = (f.adif + derived).mapValues { it.value.trim() }.filterValues { it.isNotEmpty() },
            createdAt = f.createdAt, updatedAt = System.currentTimeMillis(),
        )
        if (f.removedAudio.isNotBlank() && f.removedAudio != f.audio) voice.delete(f.removedAudio)
        // QRZ.ru did not answer (no internet, error, still waiting): keep a mark so the log can retry later.
        val savedPhotoUrl = lookupPhoto(f.call)
        val l = lookup
        val lookupMissed = hasQrzAccount &&
            (!f.infoFromQrz && (l is Lookup.Failed || l is Lookup.Loading) || (l is Lookup.Approx && l.qrzProblem != null) || (l is Lookup.FromHistory && l.problem != null))
        val finalQso = qso.copy(pendingLookup = lookupMissed || (!f.isNew && f.pendingLookup && !(f.infoFromQrz && l is Lookup.Found)))
        prefs.lastBand = f.band
        prefs.lastMode = f.mode
        prefs.lastFreq = f.freq
        prefs.lastPower = f.power
        lookupJob?.cancel()
        saveJob = scope.launch {
            lastSavedId = withContext(Dispatchers.IO) { db.save(finalQso) }
            lastSavedId?.let { keepPhoto(it, savedPhotoUrl, f.call) }
            reload(listOfNotNull(lastSavedId))
            val note = if (finalQso.pendingLookup) tr(". Данные QRZ.ru не получены: обновите их кнопкой ⟳ в логе") else ""
            if (f.isNew) { newSavedId = lastSavedId; newSavedTick++; queueHamlog(listOfNotNull(lastSavedId?.takeIf { !ru.r3xed.qsolog.data.Swl.isSwl(finalQso) })) }
            if (!quiet) say((if (f.isNew) tr("Связь с %s записана", f.call) else tr("Изменения сохранены")) + note)
        }
        pane = editReturn
        returnToNewCard(f.isNew)
        // After "＋ Следующая" or the contest's next card have opened theirs.
        if (queuedNext.isNotBlank()) javax.swing.SwingUtilities.invokeLater { openQueued(f) }
        return null
    }

    /**
     * "＋ Следующая": saves the card and opens a new one on the same band, mode and frequency with the cursor in the
     * callsign — for pile-ups and contests. Returns the error like [trySave].
     */
    fun saveAndNext(): String? {
        val f = form
        val err = trySave()
        if (err != null) return err
        newQso()
        val freq = normalizeFreq(f.freq)
        form = form.copy(band = f.band, mode = f.mode, freq = freq, rstSent = defaultRst(f.mode), rstRcvd = defaultRst(f.mode))
        formOriginal = form
        return null
    }

    // ---------- moving through lists with the keyboard ----------

    /** The log row the arrows are on (its id); the list draws it outlined and scrolls to it. */
    var logCursor by mutableStateOf<Long?>(null)
    /** The rows in the order the log shows them (groups and sorting applied), set by the list. */
    var logOrder: List<Long> = emptyList()
    /** The log's search field has the cursor: letters and arrows belong to it. */
    var searchFocused by mutableStateOf(false)

    /** ↑ ↓ PgUp PgDn: [delta] rows; [to] ±1 jumps to the first (Home) or last (End). */
    /** A field of the card over the table has the cursor (then ↑ ↓ are the field's). */
    var cardHasFocus = false

    /**
     * ↑ ↓ with a saved contact's card open over the table and no field in it: the card of the row above or below.
     * Changes are not dropped: the card asks to save or close first.
     */
    fun sayUnsaved() = say(tr("Сначала сохраните изменения (F12) или закройте карточку (Esc)"))

    fun stepTableCard(delta: Int) {
        if (hasUnsavedChanges) { sayUnsaved(); return }
        if (logCursor != form.id) logCursor = form.id
        moveLogCursor(delta)
        if (logCursor != form.id) cursorQso()?.let { edit(it) }
    }

    fun moveLogCursor(delta: Int, to: Int = 0) {
        val o = logOrder
        if (o.isEmpty()) return
        val i = o.indexOf(logCursor)
        logCursor = o[when {
            to < 0 -> 0
            to > 0 -> o.lastIndex
            i < 0 -> if (delta >= 0) 0 else o.lastIndex
            else -> (i + delta).coerceIn(0, o.lastIndex)
        }]
    }

    private fun cursorQso(): Qso? = logCursor?.let { id -> qsos.firstOrNull { it.id == id } }

    /** Enter on the log: opens the row (while picking, picks it). */
    fun openLogCursor() {
        val q = cursorQso() ?: return
        if (selecting) toggleSelected(q.id) else edit(q)
    }

    /** Space on the log: picks or unpicks the row. */
    fun toggleLogCursor() { cursorQso()?.let { toggleSelected(it.id) } }

    /** Delete on the log: the row goes (the message offers to undo), the cursor stays at that place. */
    fun deleteLogCursor() {
        val q = cursorQso() ?: return
        val o = logOrder
        val i = o.indexOf(q.id)
        logCursor = o.getOrNull(i + 1) ?: o.getOrNull(i - 1)
        delete(q)
    }

    /** Delete or Ctrl+D (⌘D) on the log: the records about to go (the picked ones, or the row under the cursor); a dialog asks. */
    var logDeleteAsk by mutableStateOf<List<Qso>?>(null)

    /** Asks before deleting the picked records or the cursor's row; false when there is nothing to delete. */
    fun askDeleteLog(): Boolean {
        val list = if (selecting) qsos.filter { it.id in selected } else listOfNotNull(cursorQso())
        if (list.isEmpty()) return false
        logDeleteAsk = list
        return true
    }

    fun confirmDeleteLog() {
        val list = logDeleteAsk ?: return
        logDeleteAsk = null
        if (!selecting && list.size == 1) return deleteLogCursor()
        val ids = list.map { it.id }.toSet()
        selected = selected - ids
        if (logCursor in ids) logCursor = null
        qsos = qsos.filter { it.id !in ids }
        allQsos = allQsos.filter { it.id !in ids }
        scope.launch {
            withContext(Dispatchers.IO) { db.deleteMany(ids) }
            reload(ids)
            _messages.send(Message(tr("Удалено связей: %s", list.size)) { restoreMany(list) })
        }
    }

    /** Ctrl+D (⌘D) in a saved card: the card asks before deleting it. */
    var askDeleteCard by mutableStateOf(false)

    /**
     * Ctrl+D (⌘D), also from the menu bar: in the log with a picked record or the cursor on a row — delete it (a dialog
     * asks); in a saved card — delete the card; otherwise the dashboard.
     */
    fun dashboardOrDelete() {
        when {
            (pane == Pane.Edit || pane == Pane.Contest) && !form.isNew -> askDeleteCard = true
            pane == Pane.Edit || pane == Pane.Contest -> {}
            pane == Pane.Empty && !searchFocused && logDeleteAsk == null && askDeleteLog() -> {}
            else -> openDashboard()
        }
    }

    /** "Экспорт и импорт…" from the ⋮ menu is open. */
    var showTransfer by mutableStateOf(false)

    /** A new card whose time will be taken on saving: it shows a running clock. */
    val timeLive: Boolean
        get() = timeOnSave && form.isNew && formOriginal.let { it != null && it.date == form.date && it.time == form.time }

    /** Ctrl+K: contest mode on or off. */
    fun toggleContestMode() {
        changeContestMode(!contestMode)
        say(if (contestMode) tr("CONTEST MODE включён") else tr("CONTEST MODE выключен"))
    }

    /** Ctrl+R: the table sync, if it is set up. */
    fun syncByKey() {
        if (sheetUrl.isBlank()) say(tr("Синхронизация не настроена: укажите адрес таблицы в настройках")) else syncSheet()
    }

    /** The history row the arrows are on (its callsign). */
    var historyCursor by mutableStateOf<String?>(null)
    /** The history's filter field has the cursor: letters belong to it. */
    var historyTyping by mutableStateOf(false)
    /** The edit dialog of the history: these callsigns (one or several); null — closed. */
    var historyEditCalls by mutableStateOf<List<String>?>(null)
    /** "Удалить из истории?" for these callsigns; null — closed. */
    var historyDeleteAsk by mutableStateOf<List<String>?>(null)

    fun moveHistoryCursor(delta: Int) {
        val list = historyShown()
        if (list.isEmpty()) return
        val i = list.indexOfFirst { it.call == historyCursor }
        historyCursor = list[if (i < 0) (if (delta >= 0) 0 else list.lastIndex) else (i + delta).coerceIn(0, list.lastIndex)].call
    }

    /** What a history key acts on: the open entry, else the picked ones, else the row under the cursor. */
    fun historyTargets(): List<String> = historyOpen?.let { listOf(it.call) }
        ?: historySelected.toList().ifEmpty { listOfNotNull(historyCursor) }

    fun openHistoryCursor() {
        val e = historyEntries.firstOrNull { it.call == historyCursor } ?: return
        if (historySelected.isNotEmpty()) toggleHistorySelected(e.call) else openHistoryEntry(e)
    }

    fun newQsoFromHistoryTarget() {
        val call = historyOpen?.call ?: historyCursor ?: return
        historyEntries.firstOrNull { it.call == call }?.let(::newQsoFromHistory)
    }

    // ---------- search history ----------

    /** Stations looked up but not logged: the "История поиска" screen, and a card filled without the internet. */
    private val searchHistory = SearchHistory(java.io.File(AppDirs.data, "search_history.json"))
    var historyOn by mutableStateOf(prefs.searchHistory); private set
    var historyEntries by mutableStateOf(searchHistory.all()); private set
    /** Callsigns picked with a long press (a click with ⌘/Ctrl on the computer): delete or edit them together. */
    var historySelected by mutableStateOf<Set<String>>(emptySet()); private set
    /** The entry shown with its map; null — the list. */
    var historyOpen by mutableStateOf<SearchEntry?>(null); private set

    fun changeHistoryOn(on: Boolean) {
        historyAsk = false
        historyOn = on
        prefs.searchHistory = on
    }

    /** "Включить историю поиска?" is on screen: switching it on says first what it is used for. */
    var historyAsk by mutableStateOf(false)

    /** The switch in the menu or on the history screen: on asks first, off is at once (the entries stay). */
    fun requestHistoryOn(on: Boolean) {
        if (on && !historyOn) historyAsk = true else changeHistoryOn(on)
    }

    fun openHistory() {
        historySelected = emptySet()
        historyOpen = null
        historyEntries = searchHistory.all()
        historyMap = false
        pane = Pane.History
    }

    /** Back: from an entry to the list, from a selection to the plain list, from the list to the log. */
    fun closeHistory() {
        when {
            historyOpen != null -> historyOpen = null
            historyMap -> historyMap = false
            historySelected.isNotEmpty() -> historySelected = emptySet()
            else -> pane = Pane.Empty
        }
    }

    fun openHistoryEntry(e: SearchEntry) { historyMap = false; historyOpen = e }

    /** Filters and order of the list; starred entries are always on top. */
    var historyFilter by mutableStateOf(HistoryFilter()); private set
    var historySort by mutableStateOf(HistorySort.DATE); private set
    /** All shown entries on one map instead of the list. */
    var historyMap by mutableStateOf(false)

    fun changeHistoryFilter(f: HistoryFilter) { historyFilter = f }
    fun changeHistorySort(s: HistorySort) { historySort = s }

    /** The list as shown: filtered, sorted, starred first. */
    fun historyShown(): List<SearchEntry> = HistoryView.of(historyEntries, historyFilter, historySort, settings.myPosition)

    /** Stars or unstars [calls] (all get the same mark: starred unless every one already is). */
    fun toggleFavorite(calls: Collection<String>) {
        val star = !calls.all { c -> historyEntries.firstOrNull { it.call == c }?.favorite == true }
        searchHistory.update(calls) { it.copy(favorite = star) }
        historyEntries = searchHistory.all()
        historyOpen = historyOpen?.let { o -> historyEntries.firstOrNull { it.call == o.call } }
        historySelected = emptySet()
    }

    fun toggleHistorySelected(call: String) {
        historySelected = if (call in historySelected) historySelected - call else historySelected + call
    }

    fun selectAllHistory() { historySelected = historyEntries.map { it.call }.toSet() }

    fun deleteHistory(calls: Collection<String>) {
        searchHistory.delete(calls)
        historyEntries = searchHistory.all()
        historySelected = historySelected - calls.toSet()
        if (historyOpen?.call in calls) historyOpen = null
        say(tr("Удалено из истории поиска: %s", calls.size))
    }

    /**
     * Sets the given fields of all [calls] at once; a null field stays as each entry has it. A new locator moves the
     * station there (the coordinates of the old answer no longer apply).
     */
    fun editHistory(calls: Collection<String>, name: String?, qth: String?, country: String?, locator: String?, note: String?) {
        val n = searchHistory.update(calls) { e ->
            val loc = locator?.trim()?.let { if (it.length >= 4) it.substring(0, 4).uppercase() + it.substring(4).lowercase() else it.uppercase() }
            e.copy(
                name = name?.trim() ?: e.name, qth = qth?.trim() ?: e.qth, country = country?.trim() ?: e.country,
                locator = loc ?: e.locator,
                lat = if (loc != null && loc != e.locator) null else e.lat, lon = if (loc != null && loc != e.locator) null else e.lon,
                note = note?.trim() ?: e.note,
            )
        }
        historyEntries = searchHistory.all()
        historyOpen = historyOpen?.let { o -> historyEntries.firstOrNull { it.call == o.call } }
        historySelected = emptySet()
        say(tr("Изменено записей: %s", n))
    }

    /** A new card for a station from the history; online, the card is refreshed as usual. */
    fun newQsoFromHistory(e: SearchEntry) {
        addQso()
        if (pane != Pane.Edit) return // the contest card fills only the callsign
        form = form.copy(
            call = e.call, name = e.name, qth = e.qth, country = e.country, locator = e.locator,
            lat = e.lat, lon = e.lon, infoFromQrz = true,
            adif = form.adif + e.adif.filter { (k, v) -> v.isNotBlank() && form.adif[k].isNullOrBlank() },
        )
        formOriginal = form
        cardFromLog = true
        editReturn = Pane.History
        loadHistory(e.call)
        lookup = Lookup.FromHistory(e)
        if (hasQrzAccount) lookupJob = scope.launch { runLookup(e.call) }
    }

    /** The card was filled from the history: the station's data as it was found earlier. */
    private fun historyFallback(call: String, problem: String?): Lookup? {
        if (!historyOn) return null
        val e = searchHistory.get(call) ?: searchHistory.get(Callsign.home(call)) ?: return null
        val f = form
        if (f.call == call && (f.infoFromQrz || (f.name.isBlank() && f.qth.isBlank() && locatorFree(f)))) {
            form = f.copy(
                name = e.name, qth = e.qth, country = e.country, locator = e.locator, lat = e.lat, lon = e.lon, infoFromQrz = true,
                adif = f.adif + e.adif.filter { (k, v) -> v.isNotBlank() && f.adif[k].isNullOrBlank() },
            )
        }
        return Lookup.FromHistory(e, problem)
    }

    /**
     * What was found about the station goes to the search history — a cache, whether or not the contact is then logged;
     * it never counts as a contact. Called when a lookup answers and, with [requireNew], when a new card closes (then the
     * corrections typed by hand are kept too).
     */
    private fun rememberSearch(requireNew: Boolean = true) {
        if (!historyOn) return
        val f = form
        if ((requireNew && !f.isNew) || f.call.length < 3) return
        val source = when (val l = lookup) {
            is Lookup.Found -> SearchSource.of(l.info.source.ifBlank { SearchSource.QRZ_RU.key })
            is Lookup.Approx -> SearchSource.HAMQTH
            is Lookup.FromHistory -> l.entry.source
            else -> return
        }
        val e = SearchEntry(
            call = f.call, name = f.name, qth = f.qth, country = f.country, locator = f.locator, lat = f.lat, lon = f.lon,
            adif = f.adif.filterKeys { it in HISTORY_FIELDS }.filterValues { it.isNotBlank() }, source = source,
        )
        if (e.isEmpty) return
        searchHistory.put(e)
        keepHistoryPhoto(f.call, lookupPhoto(f.call))
        historyEntries = searchHistory.all()
    }

    // ---------- keyboard-only work (an external keyboard on a tablet, or the computer) ----------

    /** The contact saved last from a card: ↑ or Ctrl+E opens it to fix a letter right after Enter logged it. */
    private var lastSavedId: Long? = null
    private var saveJob: Job? = null

    /** A card opened by ↑ / Ctrl+E from a new one: saving or closing it goes back to a new card. */
    private var backToNew = false

    private fun returnToNewCard(closedNew: Boolean) {
        if (!backToNew || closedNew) return
        backToNew = false
        addQso()
    }

    /** The card was opened by ↑ / Ctrl+E: the cursor goes to the callsign, so Enter and Esc work without a click. */
    var openedByKeys by mutableStateOf(false); private set

    /** Bumped by Ctrl+F: the log's search field takes the focus. */
    var searchFocus by mutableStateOf(0); private set

    fun requestSearchFocus() { searchFocus++ }

    /**
     * ↑ in an empty callsign or Ctrl+E: the last saved contact opens for editing (in the contest card — the previous
     * contest contact). Nothing happens over a card with unsaved typing.
     */
    fun editLast() {
        if (pane == Pane.Contest) { contestPrev(); return }
        if (hasUnsavedChanges) return
        val fromNew = pane == Pane.Edit && form.isNew
        val job = saveJob
        scope.launch {
            job?.join()
            val all = withContext(Dispatchers.IO) { db.all() }
            val q = all.firstOrNull { it.id == lastSavedId } ?: all.maxByOrNull { it.createdAt } ?: return@launch
            backToNew = false
            edit(q)
            backToNew = fromNew
            openedByKeys = true
        }
    }

    /**
     * Enter on a callsign field holding "20m", "CW", "14195"…: switches the band, mode or frequency and clears the field.
     * Returns false when the text is a callsign.
     */
    fun runCallCommand(): Boolean {
        val c = CallCommand.parse(form.call) ?: return false
        val untouched = form.isNew && formOriginal?.copy(call = form.call) == form
        setCall("")
        when (c) {
            is CallCommand.Band -> setBand(c.band)
            is CallCommand.Mode -> setMode(c.mode)
            is CallCommand.Freq -> {
                setFreq(c.freq)
                if (controlsRig()) {
                    freqMhz(c.freq)?.let { rigTune(Math.round(it * 1_000_000)) }
                    catTrackCard()
                }
            }
        }
        // A fresh card stays "untouched": closing it does not ask.
        if (untouched) formOriginal = form
        return true
    }

    /** Esc on a new card with something typed: a clean card on the same band, mode and frequency. */
    fun clearCard() {
        val f = form
        if (pane == Pane.Contest) {
            setCall("")
            setAdif(ContestMode.RCVD, "")
            return
        }
        rememberSearch()
        lookupJob?.cancel()
        discardCardRecording()
        if (f.audio.isNotBlank()) voice.delete(f.audio)
        newQso()
        form = form.copy(band = f.band, mode = f.mode, freq = f.freq, rstSent = defaultRst(f.mode), rstRcvd = defaultRst(f.mode))
        formOriginal = form
    }

    /** Callsigns from the log that start with what is typed, most recent first: one tap instead of the rest of the call. */
    fun callSuggestions(typed: String): List<String> {
        if (typed.length < 2) return emptyList()
        return allQsos.filter { it.call.startsWith(typed) && it.call != typed }.sortedByDescending { it.timeUtc }
            .asSequence().map { it.call }.distinct().take(3).toList()
    }

    /**
     * Same station, band and mode: a repeat (a dupe in a contest). In a contest from the book — anywhere in it, or in
     * the same tour when its dupes reset with each tour; otherwise on the card's UTC day.
     */
    fun dupeOf(f: Form): Qso? {
        val ref = f.adif[Contest.REF]
        val c = contestBook.get(ref)
        // A new card gets its tour when it is logged, that is now.
        val tour = if (c?.dupesPerTour == true) f.adif[Contest.TOUR]?.toIntOrNull().takeIf { !f.isNew } ?: c.tourAt(System.currentTimeMillis()) else null
        return Dupes.of(f.call, f.band, f.mode, ref, tour, f.date.trim(), f.id, allQsos) { DATE_FMT.format(utc(it.timeUtc)) }
    }

    fun deleteCurrent() {
        val id = form.id
        if (id == 0L) return
        scope.launch {
            val qso = withContext(Dispatchers.IO) { db.get(id) } ?: return@launch
            // In the contest card the work goes on: the waiting draft or a new card instead of the log.
            if (pane == Pane.Contest) contestDraftOrNew() else pane = editReturn
            delete(qso)
        }
    }


    // ---------- the log exchanged over Wi-Fi, without Google ----------

    /** «Синхронизация по Wi-Fi» is open. */
    var showLanSync by mutableStateOf(false)

    /** Dialogs a pane opens by itself (a date to jump to, the table's columns); see [ru.r3xed.qsolog.ui.DialogMark]. */
    var paneDialogs by mutableStateOf(0)

    /**
     * A dialog is over the window: the plain keys (Backspace, arrows, Enter, digits, letters) are its own, not the log's
     * behind it. Backspace in the address of "Обмен по Wi-Fi" asked to delete the picked contacts (GitHub #18).
     */
    val dialogOpen: Boolean
        get() = paneDialogs > 0 || showLanSync || showTransfer || showSelect || showKeys || showPalette || showRigPanel || showWhatsNew || showDonate || historyAsk ||
            exportTarget != null || contestTarget != null || uploadTarget != null || eqslInbox != null || adifImport != null || logDeleteAsk != null || historyDeleteAsk != null
    /** What the sync's window shows (see [ru.r3xed.qsolog.lan.WifiSync]). */
    var wifiState by mutableStateOf(ru.r3xed.qsolog.lan.WifiSyncState()); private set
    private val lanPending = ru.r3xed.qsolog.data.LanPending(java.io.File(AppDirs.data, "wifi-sync-pending.txt"))

    /** The address typed last time: the same device usually. */
    var lanLastAddress by mutableStateOf("")

    val wifi: ru.r3xed.qsolog.lan.WifiSync by lazy {
        ru.r3xed.qsolog.lan.WifiSync(
            file = java.io.File(AppDirs.data, "wifi-sync.json"), store = db, device = tr("Компьютер") + " · " + (if (IS_MAC) "macOS" else if (IS_WINDOWS) "Windows" else "Linux"),
            networkMark = LanMark::of,
            backup = { runCatching { writeBackup() } },
            onChanged = { uids -> scope.launch { wifiChanged(uids) } },
            onState = { scope.launch { wifiShown() } },
        ).also { wifiState = it.state }
    }

    private fun wifiShown() {
        val s = wifi.state
        // Many deletions wait for an answer: said once, wherever the user is.
        s.peers.firstOrNull { it.fingerprint in s.held && it.fingerprint !in wifiState.held }
            ?.let { say(tr("«%s» просит удалить связей: %s. Ответьте в «Синхронизация по Wi-Fi»", it.name, s.held.getValue(it.fingerprint).size)) }
        wifiState = s
    }

    private fun wifiChanged(uids: Set<String>) {
        // Contacts taken from the other device keep its change time: the Google table gets them by their UUIDs, at its next sync.
        if (SheetSync.isScriptUrl(sheetUrl)) lanPending.add(uids)
        reload()
    }

    /** The first of the contacts a device asks to delete, by callsign. */
    fun heldCalls(uids: Set<String>): String {
        val calls = allQsos.filter { it.uid in uids }.map { it.call }
        return calls.take(12).joinToString(" ") + if (calls.size > 12) " …" else ""
    }

    // ---------- table sync ----------

    /** The Apps Script address of the user's Google Sheet; sync runs only when the user asks for it. */
    var sheetUrl by mutableStateOf(prefs.sheetUrl); private set
    var sheetSyncing by mutableStateOf(false); private set
    /** The last sync's outcome, kept across restarts; [sheetOk] false for an error. */
    var sheetStatus by mutableStateOf(prefs.sheetStatus); private set
    var sheetOk by mutableStateOf<Boolean?>(null); private set

    fun changeSheetUrl(url: String) {
        val u = url.trim()
        if (u == sheetUrl) return
        sheetUrl = u
        prefs.sheetUrl = u
        // Another table: everything is sent and taken again (the script merges what it already has).
        prefs.sheetSince = ""
        prefs.sheetLastPush = 0
        sheetStatus = ""
        prefs.sheetStatus = ""
        sheetOk = null
    }

    fun syncSheet() {
        val url = sheetUrl
        if (sheetSyncing) return
        if (!SheetSync.isScriptUrl(url)) {
            sheetOk = false
            sheetStatus = tr("Вставьте адрес веб-приложения скрипта: https://script.google.com/macros/s/…/exec")
            return
        }
        sheetSyncing = true
        scope.launch {
            val r = runCatching {
                withContext(Dispatchers.IO) { SheetSync.sync(url, db, SyncState(prefs.sheetSince, prefs.sheetLastPush), extra = lanPending.read()) }
            }
            sheetSyncing = false
            val time = TIME_FMT.format(LocalDateTime.now(ZoneOffset.UTC)) + " UTC"
            r.onSuccess { res ->
                prefs.sheetSince = res.state.since
                prefs.sheetLastPush = res.state.lastPush
                lanPending.clear()
                sheetOk = true
                sheetStatus = tr("Синхронизировано в %s: отправлено %s, получено %s", time, res.sent, res.received)
                reload()
                syncSettings()
                say(tr("Журнал синхронизирован: отправлено %s, получено %s", res.sent, res.received))
            }.onFailure { e ->
                sheetOk = false
                sheetStatus = tr("Не удалось синхронизировать в %s: %s", time, e.message ?: e.javaClass.simpleName)
                say(sheetStatus)
            }
            prefs.sheetStatus = sheetStatus
        }
    }

    // ---------- the settings through a Google Table of their own (a second script; the log's stays as it was) ----------

    var settingsSyncOn by mutableStateOf(prefs.settingsSyncOn); private set
    /** The accounts of outside services go to the table too: they are then kept in Google's cloud, not only here. */
    var settingsSyncCreds by mutableStateOf(prefs.settingsSyncCreds); private set
    var settingsSyncUrl by mutableStateOf(prefs.settingsSyncUrl); private set
    var settingsSyncStatus by mutableStateOf(prefs.settingsSyncStatus); private set
    var settingsSyncing by mutableStateOf(false); private set
    var settingsSyncOk by mutableStateOf<Boolean?>(null); private set
    /** Settings were taken from the table: they work after the program starts again. */
    var settingsSyncRestart by mutableStateOf(false); private set

    fun changeSettingsSync(on: Boolean) {
        settingsSyncOn = on
        prefs.settingsSyncOn = on
        if (on) syncSettings()
    }

    fun changeSettingsSyncCreds(on: Boolean) {
        settingsSyncCreds = on
        prefs.settingsSyncCreds = on
        // What goes has changed: the next exchange sends it.
        prefs.settingsSyncHash = ""
    }

    fun changeSettingsSyncUrl(url: String) {
        val u = url.trim()
        if (u == settingsSyncUrl) return
        settingsSyncUrl = u
        prefs.settingsSyncUrl = u
        // Another table: what it holds is taken (or this device's settings sent, if it is empty).
        prefs.settingsSyncStamp = ""
        prefs.settingsSyncHash = ""
        settingsSyncStatus = ""
        prefs.settingsSyncStatus = ""
        settingsSyncOk = null
    }

    /**
     * One exchange with the settings table: the settings another device wrote there since the last time are taken
     * (they work after a restart), otherwise this device's are sent if they changed. With the log's sync and on start.
     */
    fun syncSettings() {
        if (!settingsSyncOn || settingsSyncing) return
        val url = settingsSyncUrl
        if (!SheetSync.isScriptUrl(url)) {
            settingsSyncOk = false
            settingsSyncStatus = tr("Вставьте адрес веб-приложения второго скрипта (для настроек): https://script.google.com/macros/s/…/exec")
            return
        }
        settingsSyncing = true
        scope.launch {
            val creds = settingsSyncCreds
            val r = runCatching {
                withContext(Dispatchers.IO) {
                    val remote = ru.r3xed.qsolog.data.SettingsSync.fetch(url)
                    val local = ru.r3xed.qsolog.data.SettingsSync.outgoing(prefs.syncSnapshot(), creds)
                    val state = ru.r3xed.qsolog.data.SettingsSync.State(prefs.settingsSyncStamp, prefs.settingsSyncHash)
                    when (val step = ru.r3xed.qsolog.data.SettingsSync.plan(remote, local, state, prefs.settingsSyncDevice)) {
                        is ru.r3xed.qsolog.data.SettingsSync.Step.Take -> {
                            val got = ru.r3xed.qsolog.data.SettingsSync.incoming(step.settings, creds)
                            prefs.applySync(got)
                            prefs.settingsSyncStamp = step.stamp
                            prefs.settingsSyncHash = ru.r3xed.qsolog.data.SettingsSync.hash(ru.r3xed.qsolog.data.SettingsSync.outgoing(prefs.syncSnapshot(), creds))
                            -got.size
                        }
                        ru.r3xed.qsolog.data.SettingsSync.Step.Send -> {
                            prefs.settingsSyncStamp = ru.r3xed.qsolog.data.SettingsSync.send(url, prefs.settingsSyncDevice, local)
                            prefs.settingsSyncHash = ru.r3xed.qsolog.data.SettingsSync.hash(local)
                            local.size
                        }
                        ru.r3xed.qsolog.data.SettingsSync.Step.Nothing -> 0
                    }
                }
            }
            settingsSyncing = false
            val time = TIME_FMT.format(LocalDateTime.now(ZoneOffset.UTC)) + " UTC"
            r.onSuccess { n ->
                settingsSyncOk = true
                settingsSyncStatus = when {
                    n < 0 -> tr("%s: получены настройки с другого устройства (%s). Перезапустите QSO-LOG, чтобы они вступили в силу.", time, -n)
                    n > 0 -> tr("%s: настройки отправлены в таблицу (%s)", time, n)
                    else -> tr("%s: настройки совпадают с таблицей", time)
                }
                if (n < 0) { settingsSyncRestart = true; say(settingsSyncStatus) }
            }.onFailure { e ->
                settingsSyncOk = false
                settingsSyncStatus = tr("Настройки не синхронизированы в %s: %s", time, e.message ?: e.javaClass.simpleName)
                say(settingsSyncStatus)
            }
            prefs.settingsSyncStatus = settingsSyncStatus
        }
    }

    // ---------- contest mode ----------

    /**
     * Contest mode: "Добавить QSO" opens the simplified card (callsign, reports, numbers) and "назад / вперёд" go
     * through the contest contacts. Off at every start of the app, switched on in the settings.
     */
    var contestMode by mutableStateOf(false); private set

    /** The number the next contest contact sends; goes up by one with each saved contact. */
    var contestSerial by mutableStateOf(prefs.contestSerial); private set

    fun changeContestMode(on: Boolean) {
        contestMode = on
        // The book is read only when it is needed.
        if (on) contestBookChanged()
        contestWork = null
        contestLastSaved = null
    }

    fun changeContestSerial(n: Int) {
        if (n < 1) return
        contestSerial = n
        prefs.contestSerial = n
    }

    /** Send the same [contestSentText] with every contact instead of a serial number. */
    var contestSentFixed by mutableStateOf(prefs.contestSentFixed); private set
    var contestSentText by mutableStateOf(prefs.contestSentText); private set

    fun changeContestSentFixed(on: Boolean) {
        contestSentFixed = on
        prefs.contestSentFixed = on
    }

    fun changeContestSentText(text: String) {
        contestSentText = text
        prefs.contestSentText = text
    }

    /** What the next contest contact sends: the fixed code or the serial. */
    fun contestSentNext(): String = if (contestSentFixed) contestSentText else ContestMode.serial(contestSerial)

    var contestRstShown by mutableStateOf(prefs.contestRstShown); private set

    fun changeContestRstShown(on: Boolean) {
        contestRstShown = on
        prefs.contestRstShown = on
    }

    /** VHF contests: the card has "Мой локатор" and "Локатор корр.", the report puts them after the numbers. */
    var contestGrids by mutableStateOf(prefs.contestGrids); private set

    fun changeContestGrids(on: Boolean) {
        contestGrids = on
        prefs.contestGrids = on
        // The open new card takes it at once.
        if (pane == Pane.Contest && form.isNew) form = withGrids(form)
    }

    private fun withGrids(f: Form): Form = if (!contestGrids) f.copy(adif = f.adif - ContestMode.GRIDS) else f.copy(
        myLocator = prefs.contestMyLocator.ifBlank { settings.myLocator.trim() },
        adif = f.adif + (ContestMode.GRIDS to "Y"),
    )

    /** The locator the contest card sends; kept for the next cards (a portable QTH stays for the whole contest). */
    fun setContestMyLocator(v: String) {
        val loc = v.trim().uppercase().filter { it.isLetterOrDigit() }.take(8)
        form = form.copy(myLocator = loc)
        prefs.contestMyLocator = if (loc == settings.myLocator.trim().uppercase()) "" else loc
    }

    /** The locator the other station gave (or the one from its earlier contact): QRZ.ru and HamQTH do not replace it. */
    fun setContestLocator(v: String) {
        val loc = v.trim().uppercase().filter { it.isLetterOrDigit() }.take(8)
        setLocator(loc)
        pinnedLocator = if (loc.isEmpty()) null else form.call to loc
    }

    /** The other station's locator in a VHF contest card, typed or from its earlier contact: (callsign, locator). */
    private var pinnedLocator: Pair<String, String>? = null

    /** The card's locator is the pinned one: lookups may fill the name and QTH but leave the locator alone. */
    private fun locatorFree(f: Form): Boolean = f.locator.isBlank() || pinnedLocator == (f.call to f.locator)

    private fun keepPinnedLocator(call: String) {
        val p = pinnedLocator ?: return
        val f = form
        if (f.call == call && p.first == call && f.locator != p.second) form = f.copy(locator = p.second, lat = null, lon = null, adif = f.adif - HamQth.POSITION_FIELD)
    }

    /**
     * Band, mode and frequency the contest is being worked on: taken from the last new card, so the next one stays
     * there. (The log is saved in the background, so its newest contact may not be the one just saved yet.)
     */
    private var contestWork: Form? = null

    /** The callsign of the contact the contest card has just logged: shown in place of a message. */
    var contestLastSaved by mutableStateOf<String?>(null); private set

    /** The latest contest contacts, newest first: the list under the contest card. */
    fun contestRecent(n: Int): List<Qso> = contestQsos().takeLast(n).reversed()

    // ---------- layout ----------

    /** The log's width beside the card (dp at text scale 1): dragged by the divider, kept between starts. */
    var logPaneWidth by mutableStateOf(prefs.logPaneWidth); private set

    fun changeLogPaneWidth(dp: Int, keep: Boolean) {
        logPaneWidth = dp.coerceIn(LOG_PANE_MIN, LOG_PANE_MAX)
        if (keep) prefs.logPaneWidth = logPaneWidth
    }

    // ---------- contest participants ----------

    /** The participants list beside the contest card. */
    var contestParticipantsShown by mutableStateOf(prefs.contestParticipants); private set

    fun changeContestParticipants(on: Boolean) {
        contestParticipantsShown = on
        prefs.contestParticipants = on
    }

    /** Stations of this contest (its code, any year) and of the one in work, A–Z; dupes on the card's band and mode marked. */
    fun contestParticipants(): List<ru.r3xed.qsolog.data.ContestParticipants.Participant> {
        // Without a contest from the book "the contest in work" is today's contest contacts (UTC), as for the dupes.
        val today = java.time.LocalDate.now(java.time.ZoneOffset.UTC)
        val current = if (activeContest != null) contestQsos() else contestQsos().filter { utc(it.timeUtc).toLocalDate() == today }
        return ru.r3xed.qsolog.data.ContestParticipants.of(allQsos, current, activeContest?.code, form.band, form.mode)
    }

    /** A click in the list: the callsign and the constant part of its code go into the card. */
    fun pickParticipant(p: ru.r3xed.qsolog.data.ContestParticipants.Participant) {
        setCall(p.call)
        if (form.isNew) setAdif(ContestMode.RCVD, p.exchange)
    }

    /** Contest contacts so far and in the hour before [now]: the rate in the card's header. */
    fun contestCounts(now: Long): Pair<Int, Int> {
        val list = contestQsos()
        return list.size to list.count { it.timeUtc in (now - 3_600_000L)..now }
    }

    /** A new contest card that was typed in and left by going back; it comes back at the end. */
    private var contestDraft: Form? = null

    /** Contest contacts in the order they were made: "назад / вперёд" go through them. */
    private fun contestQsos(): List<Qso> {
        // With a contest chosen in the book, only its contacts: the count, the rate and "назад / вперёд" are about it.
        val ref = activeContest?.id
        return allQsos.filter { ContestMode.isContest(it.adif) && (ref == null || it.adif[Contest.REF] == ref) }
            .sortedWith(compareBy({ it.timeUtc }, { it.createdAt }, { it.id }))
    }

    // ---------- contest book ----------

    private val contestBook = ContestBook(File(AppDirs.data, "contests.json"))
    var contests by mutableStateOf<List<Contest>>(emptyList()); private set
    /** The contest new contest-mode contacts are logged in; null — none chosen. */
    var activeContest by mutableStateOf<Contest?>(null); private set

    private fun contestBookChanged() {
        contests = contestBook.all()
        activeContest = contestBook.active()
    }

    fun openContests() {
        clearSelection()
        pane = Pane.Contests
    }

    fun closeContests() {
        pane = Pane.Empty
    }

    /** Adds or changes [c]; a new one becomes the active contest at once. */
    fun saveContest(c: Contest) {
        val isNew = contestBook.get(c.id) == null
        contestBook.put(c)
        if (isNew) contestBook.activate(c.id)
        contestBookChanged()
    }

    fun deleteContest(id: String) {
        contestBook.delete(id)
        contestBookChanged()
    }

    fun activateContest(id: String?) {
        contestBook.activate(id)
        contestBookChanged()
        contestWork = null
    }

    /** Contacts logged in [c]: the number in the book's list. */
    fun contestCount(c: Contest): Int = allQsos.count { it.adif[Contest.REF] == c.id }

    /** Position of the open contest card: "№ in the contest / of how many"; null for a new one. */
    fun contestPosition(): Pair<Int, Int>? {
        val list = contestQsos()
        val i = list.indexOfFirst { it.id == form.id }
        return if (form.isNew || i < 0) null else (i + 1) to list.size
    }

    /** Whether there is an older contest contact to go back to. */
    fun contestHasPrev(): Boolean {
        val list = contestQsos()
        return if (form.isNew) list.isNotEmpty() else list.indexOfFirst { it.id == form.id } > 0
    }

    private fun newContestQso(audio: String = "") {
        newQso(audio)
        val w = contestWork
        val f = if (w == null) form else form.copy(band = w.band, mode = w.mode, freq = normalizeFreq(w.freq))
        form = f.copy(
            rstSent = defaultRst(f.mode), rstRcvd = defaultRst(f.mode),
            adif = f.adif + (ContestMode.FIELD to "Y") + (ContestMode.SENT to contestSentNext()) +
                listOfNotNull(activeContest?.let { Contest.REF to it.id }),
        )
        form = withGrids(form)
        formOriginal = form
        pane = Pane.Contest
        catFollowNewCard()
    }

    /**
     * "Записать" (Enter in the received number): saves the contact with the time of saving, moves the number on and
     * opens the next card on the same band and mode. On a saved contact — the next one. Returns the error like [trySave].
     */
    fun contestSaveAndNext(): String? {
        val f = form
        if (!f.isNew) return contestNext()
        contestError(f)?.let { return it }
        val ms = System.currentTimeMillis()
        val now = utc(ms)
        // The contest it was logged in, with its code and the tour of this moment: the report finds it by them.
        val stamp = contestBook.get(f.adif[Contest.REF])?.let { Contest.stamp(it, ms) }.orEmpty()
        form = f.copy(date = DATE_FMT.format(now), time = TIME_FMT.format(now), adif = f.adif - Contest.TOUR + stamp)
        val err = save(quiet = true)
        if (err != null) {
            pane = Pane.Contest
            return err
        }
        contestLastSaved = f.call
        contestWork = f
        if (!contestSentFixed) changeContestSerial(ContestMode.nextSerial(f.adif[ContestMode.SENT].orEmpty(), contestSerial))
        contestDraft = null
        newContestQso()
        return null
    }

    /** "назад": the previous contest contact. Changes to a saved one are saved; a typed new card waits as a draft. */
    fun contestPrev(): String? {
        val list = contestQsos()
        val f = form
        val target = if (f.isNew) list.lastOrNull() else list.getOrNull(list.indexOfFirst { it.id == f.id } - 1)
        return if (target == null) null else contestOpen(target)
    }

    /** Opens [target] in the contest card, as "назад" does: the open card is saved or kept as a draft first. */
    fun contestOpen(target: Qso): String? {
        val f = form
        if (!f.isNew && f.id == target.id) return null
        contestLastSaved = null
        if (f.isNew) {
            contestWork = f
            contestDraft = f.takeIf { it.call.isNotBlank() || !it.adif[ContestMode.RCVD].isNullOrBlank() }
        } else if (hasUnsavedChanges) {
            contestError(f)?.let { return it }
            save()?.let { pane = Pane.Contest; return it }
        }
        edit(target)
        pane = Pane.Contest
        return null
    }

    /** "вперёд" from a saved contact: the next one, and after the last — the draft or a new card. */
    private fun contestNext(): String? {
        val list = contestQsos()
        val f = form
        if (hasUnsavedChanges) {
            contestError(f)?.let { return it }
            save()?.let { pane = Pane.Contest; return it }
        }
        val next = list.getOrNull(list.indexOfFirst { it.id == f.id } + 1)
        if (next != null) edit(next) else contestDraftOrNew()
        pane = Pane.Contest
        return null
    }

    /** After the last contest contact: the card typed in and left by going back, or a new one. */
    private fun contestDraftOrNew() {
        val draft = contestDraft
        newContestQso()
        if (draft == null) return
        contestDraft = null
        form = draft.copy(adif = draft.adif + (ContestMode.SENT to (draft.adif[ContestMode.SENT] ?: contestSentNext())))
        loadHistory(draft.call)
        // The lookup may have been cut short by going back.
        if (draft.call.length >= MIN_LOOKUP_LENGTH && !draft.infoFromQrz && draft.name.isBlank()) retryLookup()
    }

    /**
     * A contest contact needs the number the other station gave: without it the report line ends after the RST and
     * the judges' software does not count the contact. (The callsign is checked by [save].)
     */
    private fun contestError(f: Form): String? =
        if (f.call.length >= 3 && f.adif[ContestMode.RCVD].isNullOrBlank()) CONTEST_RCVD_ERROR else null

    /** Closing the contest card: a new card with something typed, or changes to a saved one, ask first. */
    val contestTyped: Boolean
        get() = if (form.isNew) form.call.isNotBlank() || !form.adif[ContestMode.RCVD].isNullOrBlank() else hasUnsavedChanges

    // ---------- settings ----------

    fun updateSettings(s: StationSettings) {
        val credentialsChanged = s.qrzLogin != settings.qrzLogin || s.qrzPassword != settings.qrzPassword
        val siteChanged = s.qrzSiteEmail != settings.qrzSiteEmail || s.qrzSitePassword != settings.qrzSitePassword
        val comChanged = s.qrzComLogin != settings.qrzComLogin || s.qrzComPassword != settings.qrzComPassword
        val hamqthChanged = s.hamqthLogin != settings.hamqthLogin || s.hamqthPassword != settings.hamqthPassword
        val qrzcqChanged = s.qrzcqLogin != settings.qrzcqLogin || s.qrzcqPassword != settings.qrzcqPassword
        val comXmlChanged = s.qrzComXmlLogin != settings.qrzComXmlLogin || s.qrzComXmlPassword != settings.qrzComXmlPassword
        settings = s
        syncActiveStation(s)
        // Written a moment after typing stops, so the keychain is not touched on every keystroke.
        saveSettingsJob?.cancel()
        saveSettingsJob = scope.launch {
            delay(500)
            withContext(Dispatchers.IO) { prefs.save(s) }
        }
        if (credentialsChanged) {
            qrz.reset()
            qrzOk = null
            qrzStatus = null
        }
        if (siteChanged) {
            qrzSite.reset()
            qrzSiteOk = null
            qrzSiteStatus = null
        }
        if (hamqthChanged) {
            hamqthBook.reset()
            callbookStatus = callbookStatus - "hamqth"
        }
        if (comXmlChanged) {
            qrzComXml.reset()
            callbookStatus = callbookStatus - "qrzcomxml"
        }
        if (qrzcqChanged) {
            qrzCq.reset()
            callbookStatus = callbookStatus - "qrzcq"
        }
        if (comChanged) {
            qrzCom.reset()
            qrzComOk = null
            qrzComStatus = null
        }
    }

    /** "Проверить вход" of HamQTH ("hamqth"), QRZCQ ("qrzcq") and QRZ.com's XML API ("qrzcomxml"): logged in or not, and what was said. */
    var callbookStatus by mutableStateOf<Map<String, Pair<Boolean?, String>>>(emptyMap()); private set

    fun testCallbook(which: String) {
        scope.launch {
            callbookStatus = callbookStatus + (which to (null to tr("Проверяю…")))
            val result: Pair<Boolean?, String> = try {
                val note = when (which) {
                    "hamqth" -> { hamqthBook.reset(); hamqthBook.check(); "" }
                    "qrzcomxml" -> { qrzComXml.reset(); qrzComXml.check() }
                    else -> { qrzCq.reset(); qrzCq.check(); "" }
                }
                true to tr("Вход выполнен") + note
            } catch (e: QrzException) {
                false to (e.message ?: "")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                false to (if (e is java.net.UnknownHostException) tr("Нет интернета") else e.message ?: e.javaClass.simpleName)
            }
            callbookStatus = callbookStatus + (which to result)
        }
    }

    /** Result of "Проверить вход" for the QRZ.com account. */
    var qrzComStatus by mutableStateOf<String?>(null); private set
    var qrzComOk by mutableStateOf<Boolean?>(null); private set

    fun testQrzCom() {
        scope.launch {
            qrzComOk = null
            qrzComStatus = tr("Проверяю…")
            qrzCom.reset()
            try {
                qrzCom.login()
                qrzComOk = true
                qrzComStatus = tr("Вход выполнен")
            } catch (e: QrzException) {
                qrzComOk = false
                qrzComStatus = e.message
            } catch (e: Exception) {
                qrzComOk = false
                qrzComStatus = networkError(e).replace("api.qrz.ru", "www.qrz.com").replace("QRZ.ru", "QRZ.com")
            }
        }
    }

    // ---------- CAT ----------

    private companion object {
        const val RIG_HOLD_MS = 700L
    }

    var catConfig by mutableStateOf(prefs.cat); private set
    var catStatus by mutableStateOf<CatStatus>(CatStatus.Off); private set
    private var catSession: CatSession? = null
    private var catRestartJob: Job? = null

    /**
     * What the new card had or the radio last wrote into it. A field that no longer matches was changed by hand:
     * the radio leaves it alone in this card. Null — the card does not follow the radio (a saved contact).
     */
    private data class CatWrote(val freq: String, val band: String, val mode: String, val rst: String)
    private var catWrote: CatWrote? = null

    fun changeCat(c: CatConfig) {
        val old = catConfig
        catConfig = c
        prefs.cat = c
        // Only what the card takes changed: the link stays. Typing an address: reconnect once the typing pauses.
        val relink = c.copy(
            followFreq = old.followFreq, followMode = old.followMode, sMeterToRst = old.sMeterToRst, control = old.control,
            serve = old.serve, servePort = old.servePort, serveLan = old.serveLan,
            sdrSync = old.sdrSync, sdrHost = old.sdrHost, sdrPort = old.sdrPort,
        ) != old
        if (c.serve != old.serve || c.servePort != old.servePort || c.serveLan != old.serveLan) restartServer()
        if (!relink && (c.sdrSync != old.sdrSync || c.sdrHost != old.sdrHost || c.sdrPort != old.sdrPort)) {
            sdrRestartJob?.cancel()
            sdrRestartJob = scope.launch {
                if (c.sdrSync == old.sdrSync) delay(700)
                restartSdr()
            }
        }
        if (relink) {
            catRestartJob?.cancel()
            catRestartJob = scope.launch {
                if (c.enabled == old.enabled) delay(700)
                restartCat()
            }
        }
    }

    fun restartCat() {
        catRestartJob?.cancel()
        catSession?.stop()
        catSession = null
        catStatus = CatStatus.Off
        val c = catConfig
        // The server goes with CAT: on when both are, off when CAT is switched off.
        if ((rigServer != null) != (c.enabled && c.serve)) restartServer()
        restartSdr()
        if (!c.enabled) return
        lateinit var session: CatSession
        session = CatSession(c, { CatDesktop.open(c) }, { st -> scope.launch { if (catSession === session) onCat(st) } },
            // OmniRig answers from the memory of this computer: asked often, its news reaches the SDR and the card at once.
            pollMs = if (c.protocol == ru.r3xed.qsolog.cat.CatProtocol.OMNIRIG) 50 else 250,
            openAt = if (c.serial) ({ b -> CatDesktop.open(c, b) }) else null,
            onBaud = { b -> scope.launch { if (catSession === session) { catConfig = catConfig.copy(baud = b); prefs.cat = catConfig } } },
            onSpotClick = { call, hz -> scope.launch { if (catSession === session) tciSpotClicked(call, hz) } })
        catSession = session
        session.start()
    }

    // ---------- my transceivers (GitHub #26): one in work, its settings are [catConfig] and [cwConfig] ----------

    /** "Мои трансиверы"; the list is empty while there is only the one set up. */
    var rigProfiles by mutableStateOf(prefs.rigProfiles); private set

    private fun saveRigs(s: ru.r3xed.qsolog.cat.RigProfiles.State) {
        rigProfiles = s
        prefs.rigProfiles = s
    }

    /** Another transceiver in work: CAT leaves the one's port and opens the other's; the telegraph key moves along. */
    fun switchRig(id: String) {
        val s = rigProfiles.synced(catConfig, cwConfig)
        val p = s.list.firstOrNull { it.id == id } ?: return
        if (id == s.active) return
        // Never leave a radio on the air behind.
        stopCw()
        val on = catConfig.enabled
        saveRigs(s.copy(active = id))
        val cat = ru.r3xed.qsolog.cat.RigProfiles.cat(catConfig, p)
        val cw = ru.r3xed.qsolog.cat.RigProfiles.cw(cwConfig, p)
        // The key may sit on the CAT's own port: the old link goes first.
        if (cw != cwConfig) changeCw(cw)
        if (cat != catConfig) changeCat(cat)
        if (on) restartCat()
    }

    /** Ctrl+Shift+G: the next of one's transceivers, round. */
    fun nextRig() {
        val p = rigProfiles.next() ?: run { say(tr("Трансивер один: второй добавьте в настройках, «Оборудование и программы»")); return }
        switchRig(p.id)
        say(tr("Трансивер: %s", ru.r3xed.qsolog.cat.RigProfiles.name(p)))
    }

    fun addRig() {
        stopCw()
        saveRigs(rigProfiles.added(java.util.UUID.randomUUID().toString(), java.util.UUID.randomUUID().toString(), catConfig, cwConfig))
    }

    fun renameRig(title: String) = saveRigs(rigProfiles.renamed(title.take(24)))

    /** Takes the transceiver in work off the list; the next one goes to work. */
    fun deleteRig() {
        val old = rigProfiles.active
        val next = rigProfiles.next() ?: return
        switchRig(next.id)
        saveRigs(rigProfiles.removed(old))
    }

    // ---------- an SDR on TCI kept on the transceiver's frequency (SDRoxide as the TS-590's panorama) ----------

    var sdrStatus by mutableStateOf<CatStatus>(CatStatus.Off); private set
    private var sdrSession: CatSession? = null
    private var sdrRestartJob: Job? = null
    private val rigBridge = ru.r3xed.qsolog.cat.RigBridge(
        toRadio = { cmd -> catSession?.send(cmd) },
        toSdr = { cmd -> sdrSession?.send(cmd) },
    )

    fun restartSdr() {
        sdrRestartJob?.cancel()
        sdrSession?.stop()
        sdrSession = null
        sdrStatus = CatStatus.Off
        rigBridge.sdrLost()
        val c = catConfig
        if (!c.bridgeSdr) return
        val sc = c.sdrConfig()
        lateinit var session: CatSession
        // A short pause: TCI changes are read as soon as they come, the SDR's tuning reaches the transceiver at once.
        session = CatSession(sc, { CatDesktop.open(sc) }, { st -> scope.launch { if (sdrSession === session) onSdr(st) } }, pollMs = 40)
        sdrSession = session
        session.start()
    }

    private fun onSdr(st: CatStatus) {
        if (!sameRig(sdrStatus, st)) sdrStatus = st
        val s = (st as? CatStatus.Connected)?.takeIf { !it.silent }?.state
        if (s == null) rigBridge.sdrLost() else rigBridge.fromSdr(s)
    }

    // ---------- the radio shared with JTDX, WSJT-X… (a Hamlib rigctld server) ----------

    var rigServerStatus by mutableStateOf<ru.r3xed.qsolog.cat.RigServerStatus>(ru.r3xed.qsolog.cat.RigServerStatus.Off); private set
    private var rigServer: ru.r3xed.qsolog.cat.RigServer? = null

    fun restartServer() {
        rigServer?.stop()
        rigServer = null
        rigServerStatus = ru.r3xed.qsolog.cat.RigServerStatus.Off
        val c = catConfig
        if (!c.enabled || !c.serve) return
        lateinit var srv: ru.r3xed.qsolog.cat.RigServer
        srv = ru.r3xed.qsolog.cat.RigServer(
            c.servePort, c.serveLan,
            state = { catRig },
            send = { cmd -> catSession?.send(cmd) },
            onStatus = { st -> scope.launch { if (rigServer === srv) rigServerStatus = st } },
        )
        rigServer = srv
        srv.start()
    }

    val remote = RemoteDesktop(this, prefs)

    /** "FT8 / FT4": receiving on the computer itself, see [ru.r3xed.qsolog.ft8.Ft8Desktop]. */
    val ft8 by lazy { ru.r3xed.qsolog.ft8.Ft8Desktop(this, prefs) }

    fun openFt8() { outsideCard { pane = Pane.Ft8 } }

    internal fun ft8Mark(d: ru.r3xed.qsolog.ft8.Ft8Decode, ft4: Boolean): ru.r3xed.qsolog.data.DxMark {
        if (d.msg.from.isEmpty()) return ru.r3xed.qsolog.data.DxMark.NONE
        val idx = dxAlertIndex?.takeIf { it.first === allQsos }?.second ?: ru.r3xed.qsolog.data.DxLogIndex(allQsos).also { dxAlertIndex = allQsos to it }
        val khz = (catRig?.freqHz ?: return ru.r3xed.qsolog.data.DxMark.NONE) / 1000.0
        return idx.mark(ru.r3xed.qsolog.data.DxSpot(call = d.msg.from, khz = khz, spotter = "", comment = if (ft4) "FT4" else "FT8", timeUtc = d.slotMs))
    }

    fun ft8Bands(ft4: Boolean): List<Pair<String, Long>> =
        ru.r3xed.qsolog.data.BANDS.filter { it in enabledBands }.mapNotNull { b -> BandPlan.freq(b, if (ft4) "FT4" else "FT8")?.let { b to it } }

    fun ft8Tune(hz: Long, ft4: Boolean) { rigTune(hz); CatModes.toRadio(if (ft4) "FT4" else "FT8", hz)?.let(::rigSend) }

    /** A station of the list into a new card; closing it leads back to the list. */
    fun ft8Card(d: ru.r3xed.qsolog.ft8.Ft8Decode, ft4: Boolean) {
        val mode = if (ft4) "FT4" else "FT8"
        newQso()
        editReturn = Pane.Ft8
        catRig?.freqHz?.let { setFreq(ru.r3xed.qsolog.cat.CatFormat.mhz(it)) }
        if (form.mode != mode) form = withMode(form, mode)
        form = form.copy(rstSent = ru.r3xed.qsolog.ft8.Ft8.report(d.snr))
        setCall(d.msg.from)
    }

    /** A phone of the remote station tunes the radio: the frequency and the mode, nothing else. */
    internal fun remoteCommand(c: ru.r3xed.qsolog.cat.CatCommand) {
        if (c is ru.r3xed.qsolog.cat.CatCommand.Freq || c is ru.r3xed.qsolog.cat.CatCommand.Mode) catSession?.send(c)
    }

    fun stopServer() {
        wifi.stop()
        remote.stop()
        rigServer?.stop()
        rigServer = null
    }

    fun stopCat() {
        catSession?.stop()
        catSession = null
        sdrSession?.stop()
        sdrSession = null
    }

    fun catPorts(): List<CatDevice> = CatDesktop.ports()

    /** The radio's latest state over CAT, while it answers. */
    val catRig: RigState? get() = (catStatus as? CatStatus.Connected)?.takeIf { !it.silent }?.state

    /** The dial WSJT-X or JTDX reported (its Status message), and who sent it. */
    var digiRig by mutableStateOf<RigState?>(null); private set
    var digiRigFrom by mutableStateOf(""); private set

    /**
     * The radio's state: from CAT when it answers, else from WSJT-X or JTDX — they hold the radio's port themselves and
     * tell its dial over UDP. Their state counts while the program is heard (a heartbeat every 15 s).
     */
    val rig: RigState? get() = catRig ?: digiRig?.takeIf { d ->
        val heard = (digiStatus as? DigiStatus.Listening)?.heardAt ?: 0
        System.currentTimeMillis() - maxOf(d.at, heard) < 45_000
    }

    /** Where [rig] comes from: "TRX" for CAT, the program's name for WSJT-X / JTDX. */
    val rigSource: String get() = if (catRig != null) "TRX" else digiRigFrom.substringBefore(' ').ifBlank { "UDP" }

    /** The new card opened for the program's DX Call: its [editSession], or -1. */
    private var digiCardSession = -1
    /** The program's last DX Call: Status comes every second, the card follows only a change. */
    private var digiDx = ""
    /** The station whose contact WSJT-X has just logged while it is still its DX Call; "" — none. */
    private var digiLoggedCall = ""
    private var digiLoggedQuiet = false

    private val digiCardOpen: Boolean
        get() = digiCardSession == editSession && pane == Pane.Edit && form.isNew

    /**
     * "Открывать карточку QSO при выборе корреспондента": a double click on a callsign in WSJT-X or JTDX opens the new
     * card for it, another station replaces the callsign, a cleared DX Call closes the card if nothing was typed in it.
     * A card being filled by hand, an opened contact or another pane is left alone: the contact is logged as before.
     * The window is not brought forward: the keyboard stays with WSJT-X.
     */
    private fun onDigiDx(m: ru.r3xed.qsolog.digi.Wsjtx.Message.Status, openCard: Boolean = digiConfig.openCard) {
        val dx = m.dxCall.trim().uppercase()
        // The station just logged is called again (DX Call unchanged, transmitting): the card opens anew and shows the
        // repeat (GitHub #17); otherwise Status repeats itself every second and only a change counts.
        // A pause after the log first: the 73 still going out when WSJT-X logs is not a new call.
        if (!m.transmitting && digiLoggedCall.isNotEmpty()) digiLoggedQuiet = true
        val again = dx.isNotEmpty() && dx == digiLoggedCall && digiLoggedQuiet && m.transmitting
        if (dx == digiDx && !again) return
        digiDx = dx
        digiLoggedCall = ""
        if (!openCard) return
        if (dx.isEmpty()) {
            if (digiCardOpen && form.comment.isBlank() && form.audio.isBlank() && cardRecordingSince == null) {
                digiCardSession = -1
                closeEditor()
            }
            return
        }
        if (!digiCardOpen) {
            val free = pane == Pane.Empty || pane == Pane.Map || (pane == Pane.Edit && form.isNew && form.call.isEmpty() && !hasUnsavedChanges)
            if (!free) return
            if (pane != Pane.Edit) newQso()
            digiCardSession = editSession
        }
        setCall(dx)
        m.mode.uppercase().takeIf { it in MODES && it != form.mode }?.let { form = withMode(form, it) }
    }

    private fun onDigiDial(m: ru.r3xed.qsolog.digi.Wsjtx.Message.Status) {
        digiRig = RigState(freqHz = m.dialHz, radioMode = m.mode.ifBlank { null })
        digiRigFrom = m.id
        if (catRig == null) rig?.let(::applyRig)
    }

    /** The same but for the time of the answer: nothing to draw anew (the radio answers 4–30 times a second). */
    private fun sameRig(a: CatStatus, b: CatStatus): Boolean =
        a is CatStatus.Connected && b is CatStatus.Connected && a.what == b.what && a.silent == b.silent && a.state?.copy(at = 0) == b.state?.copy(at = 0)

    private fun onCat(st: CatStatus) {
        val wasUp = catRig != null
        if (!sameRig(catStatus, st)) catStatus = st
        // TCI has just answered: the cluster's spots go onto the SDR's panorama.
        if (!wasUp && catRig != null && catConfig.protocol == ru.r3xed.qsolog.cat.CatProtocol.TCI) tciAllSpots()
        catRig?.let { r ->
            noteCatMode(r)
            rememberBand(r)
            // Before the card follows the radio: its mode is still that of the station left behind.
            markWhenLeft(r)
            applyRig(r)
        }
        if (catConfig.bridgeSdr) catRig?.let(rigBridge::fromRadio) ?: rigBridge.radioLost()
    }

    // ---------- the transceiver panel: the app tunes the radio ----------

    /** The transceiver panel (a click on the TRX line, or its key) is open. */
    var showRigPanel by mutableStateOf(false)

    // ---------- TCI: CW text, spots on the SDR's panorama ----------

    /** A command straight to a TCI radio; false when CAT is not TCI or not connected. */
    fun rigRaw(text: String): Boolean {
        if (catConfig.protocol != ru.r3xed.qsolog.cat.CatProtocol.TCI) return false
        val s = catSession?.takeIf { it.connected } ?: return false
        s.send(CatCommand.Raw(text))
        return true
    }

    private fun tciSpotColor(s: DxSpot): Long {
        val idx = dxAlertIndex?.takeIf { it.first === allQsos }?.second ?: ru.r3xed.qsolog.data.DxLogIndex(allQsos).also { dxAlertIndex = allQsos to it }
        return when (idx.mark(s)) {
            ru.r3xed.qsolog.data.DxMark.NEW_COUNTRY -> 0xFFE53935L
            ru.r3xed.qsolog.data.DxMark.NEW_REGION, ru.r3xed.qsolog.data.DxMark.NEW_RDA, ru.r3xed.qsolog.data.DxMark.NEW_BAND -> 0xFFFB8C00L
            ru.r3xed.qsolog.data.DxMark.NEW_MODE -> 0xFFFDD835L
            ru.r3xed.qsolog.data.DxMark.WORKED -> 0xFF9E9E9EL
            ru.r3xed.qsolog.data.DxMark.NONE -> 0xFF42A5F5L
        }
    }

    private fun tciSpotText(s: DxSpot) = ru.r3xed.qsolog.cat.TciDriver.spot(s.call, s.mode, s.hz, tciSpotColor(s), s.comment.ifBlank { s.spotter })

    /** A new spot onto the panorama; the ones the list has let go (too old) leave it. */
    private fun tciSpots(was: List<DxSpot>, new: DxSpot) {
        if (catConfig.protocol != ru.r3xed.qsolog.cat.CatProtocol.TCI || catRig == null) return
        val now = dxSpots.map { it.call }.toSet()
        was.map { it.call }.distinct().filter { it !in now }.forEach { rigRaw(ru.r3xed.qsolog.cat.TciDriver.spotDelete(it)) }
        rigRaw(tciSpotText(new))
    }

    private fun tciAllSpots() {
        if (!rigRaw(ru.r3xed.qsolog.cat.TciDriver.SPOT_CLEAR)) return
        dxSpots.take(150).forEach { rigRaw(tciSpotText(it)) }
    }

    /** A spot clicked on the SDR's panorama: the card for that station (the SDR has tuned itself). */
    private fun tciSpotClicked(call: String, hz: Long) {
        val s = dxSpots.firstOrNull { it.call.equals(call, ignoreCase = true) }
            ?: DxSpot(khz = hz / 1000.0, call = call, spotter = "", comment = "", timeUtc = System.currentTimeMillis())
        workSpot(if (hz > 0) s.copy(khz = hz / 1000.0) else s, tune = false)
    }

    // ---------- DX cluster ----------

    var dxConfig by mutableStateOf(prefs.dxCluster); private set
    var dxStatus by mutableStateOf<DxStatus>(DxStatus.Off); private set
    /** Spots, newest first; the same station on the same frequency is one spot. */
    var dxSpots by mutableStateOf<List<DxSpot>>(emptyList()); private set
    /** What the node said besides spots (greeting, answers to commands): the last lines, for the command window. */
    var dxLines by mutableStateOf<List<String>>(emptyList()); private set
    /** The list's filters, kept while the app runs: a band (null — all), the mode groups (empty — all), new only. */
    var dxBand by mutableStateOf<String?>(null)
    var dxGroups by mutableStateOf<Set<String>>(emptySet())
    var dxOnlyNew by mutableStateOf(false)
    /** The list by frequency (low to high) instead of newest first; kept between runs. */
    var dxByFreq by mutableStateOf(prefs.text("dx_sort_freq") == "true"); private set

    fun toggleDxByFreq() {
        dxByFreq = !dxByFreq
        prefs.putText("dx_sort_freq", dxByFreq.toString())
    }

    /** "Одной строкой": each spot in a single low row; kept between runs. */
    var dxOneLine by mutableStateOf(prefs.text("dx_one_line") == "true"); private set

    fun toggleDxOneLine() {
        dxOneLine = !dxOneLine
        prefs.putText("dx_one_line", dxOneLine.toString())
    }

    /** The cluster's list as shown (after the filters) and the bands that have spots: set by the screen for its keys. */
    var dxShownSpots: List<ru.r3xed.qsolog.data.DxSpot> = emptyList()
    var dxShownBands: List<String> = emptyList()
    /** The spot the arrows are on (its key, see [dxSpotKey]); null — none yet. */
    var dxCursor by mutableStateOf<String?>(null)
    /** The cluster's dialogs; while one is open the list's keys are the dialog's typing. */
    var dxSpotDialog by mutableStateOf(false)
    var dxCommandDialog by mutableStateOf(false)
    var dxSettingsDialog by mutableStateOf(false)

    /** "Свои отметки": see [OwnMarks]. They live while the program runs; 0 minutes — switched off. */
    var ownMarks by mutableStateOf<List<ru.r3xed.qsolog.data.OwnMark>>(emptyList()); private set
    var ownMarkMinutes by mutableStateOf(prefs.text("bandmap_own_minutes").toIntOrNull() ?: ru.r3xed.qsolog.data.OwnMarks.DEFAULT_MINUTES); private set

    fun changeOwnMarkMinutes(m: Int) {
        ownMarkMinutes = m
        prefs.putText("bandmap_own_minutes", m.toString())
        if (m == 0) ownMarks = emptyList()
    }

    /** Where the radio was when the callsign of the open card was typed, Hz. */
    private var callHz: Long? = null

    /**
     * The callsign of the open new card becomes a mark at [callHz]. Nothing else of the contact may have been typed: a number
     * received, a comment, a name by hand mean the contact is going on.
     */
    private fun markCall(): Boolean {
        val hz = callHz ?: return false
        val f = form
        if (ownMarkMinutes == 0 || !bandmapOpen || (pane != Pane.Edit && pane != Pane.Contest) || !f.isNew || !ru.r3xed.qsolog.data.OwnMarks.worth(f.call)) return false
        if (!f.adif[ContestMode.RCVD].isNullOrBlank() || f.comment.isNotBlank() || f.audio.isNotBlank()) return false
        if (!f.infoFromQrz && (f.name.isNotBlank() || f.qth.isNotBlank())) return false
        if (f.rstRcvd.isNotBlank() && f.rstRcvd != defaultRst(f.mode)) return false
        ownMarks = ru.r3xed.qsolog.data.OwnMarks.add(ownMarks, ru.r3xed.qsolog.data.OwnMark(f.call, hz, f.mode, System.currentTimeMillis()), ownMarkMinutes)
        callHz = null
        return true
    }

    /** The radio has left the frequency of an unlogged callsign: it stays on the bandmap, the field is free for the next one. */
    private fun markWhenLeft(r: RigState) {
        val at = callHz ?: return
        val now = r.freqHz ?: return
        if (System.currentTimeMillis() < rigHoldUntil || r.tx == true || !ru.r3xed.qsolog.data.OwnMarks.left(at, now, form.mode)) return
        val call = form.call
        if (!markCall()) return
        setCall("")
        say(tr("%s — отметка на бендмапе", call)) { if (form.isNew && form.call.isBlank() && (pane == Pane.Edit || pane == Pane.Contest)) setCall(call) }
    }

    fun dxSpotKey(s: ru.r3xed.qsolog.data.DxSpot) = s.call + "|" + s.khz + "|" + s.timeUtc

    /**
     * A key on the cluster's list: "Up"/"Down" move, "Enter" works the spot (the radio tuned), "Shift+Enter" — the card
     * only, "S" — one's own spot, "1"–"9" — the n-th band that has spots, "0" — all bands.
     */
    fun dxKey(k: String?): Boolean {
        if (k == null || dxSpotDialog || dxCommandDialog || dxSettingsDialog) return false
        val list = dxShownSpots
        val i = list.indexOfFirst { dxSpotKey(it) == dxCursor }
        when (k) {
            "Down" -> list.getOrNull(if (i < 0) 0 else (i + 1).coerceAtMost(list.lastIndex))?.let { dxCursor = dxSpotKey(it) }
            "Up" -> list.getOrNull(if (i < 0) 0 else (i - 1).coerceAtLeast(0))?.let { dxCursor = dxSpotKey(it) }
            "Enter", "Shift+Enter" -> (list.getOrNull(i) ?: list.firstOrNull())?.let { workSpot(it, tune = k == "Enter") } ?: return false
            "S" -> if (dxStatus is ru.r3xed.qsolog.data.DxStatus.Connected) dxSpotDialog = true else return false
            "0" -> dxBand = null
            else -> {
                val n = k.toIntOrNull() ?: return false
                dxBand = dxShownBands.getOrNull(n - 1) ?: return false
            }
        }
        return true
    }
    private var dxClient: ru.r3xed.qsolog.data.DxClusterGroup? = null
    private var dxStopJob: Job? = null
    private var dxReconnectJob: Job? = null

    fun changeDxConfig(c: DxClusterConfig) {
        if (c == dxConfig) return
        val was = dxConfig
        val relogin = dxClient != null && c.login != was.login
        val servers = dxClient != null && c.servers != was.servers
        dxConfig = c
        prefs.dxCluster = c
        // Typed login: connected once the typing pauses, not on every letter; servers on and off — at once, the others stay.
        if (relogin) {
            dxReconnectJob?.cancel()
            dxReconnectJob = scope.launch {
                delay(1500)
                stopDx()
                dxSpots = emptyList()
                startDx()
            }
        } else if (servers) {
            if (c.servers.none { it in was.servers }) dxSpots = emptyList()
            dxClient?.start(c)
        }
    }

    /** The cluster in its own window ("Отдельное окно: DX-кластер"); open again after a restart if it was open when the program closed. */
    private var dxWindowOpenState by mutableStateOf(prefs.separateDx && prefs.text("window_dx_open") == "true")
    var dxWindowOpen: Boolean
        get() = dxWindowOpenState
        private set(v) {
            dxWindowOpenState = v
            prefs.putText("window_dx_open", v.toString())
        }

    fun openDxCluster() {
        if (separateDx) dxWindowOpen = true else pane = Pane.DxCluster
    }

    /** The menu and the key: in its own window the cluster opens beside the card; in the pane — after the card. */
    fun openDxClusterAnywhere() {
        if (separateDx) openDxCluster() else outsideCard(::openDxCluster)
    }

    fun closeDxCluster() {
        if (dxWindowOpen) dxWindowOpen = false else pane = Pane.Empty
    }

    /** The bandmap: always a window of its own; open again after a restart if it was open when the program closed. */
    var bandmapOpen by mutableStateOf(prefs.text("window_bandmap_open") == "true"); private set

    fun openBandmap() {
        bandmapOpen = true
        prefs.putText("window_bandmap_open", "true")
    }

    fun closeBandmap() {
        bandmapOpen = false
        prefs.putText("window_bandmap_open", "false")
    }

    /** The bandmap's scale, dp per kHz (see BANDMAP_ZOOMS). */
    var bandmapZoom by mutableStateOf(prefs.text("window_bandmap_zoom").toFloatOrNull()?.takeIf { it in ru.r3xed.qsolog.ui.BANDMAP_ZOOMS } ?: 2f); private set

    fun changeBandmapZoom(z: Float) {
        bandmapZoom = z
        prefs.putText("window_bandmap_zoom", z.toString())
    }

    /** The cluster's band and mode chips follow the radio. */
    var dxFollowRig by mutableStateOf(prefs.dxFollowRig); private set

    fun toggleDxFollowRig() {
        dxFollowRig = !dxFollowRig
        prefs.dxFollowRig = dxFollowRig
        if (!dxFollowRig) { dxBand = null; dxGroups = emptySet() }
    }

    /** The user let the node go ("Отключиться"): the list no longer connects by itself until "Подключиться". */
    var dxManualOff by mutableStateOf(false); private set

    fun dxDisconnect() {
        dxManualOff = true
        dxStopJob?.cancel()
        stopDx()
    }

    fun dxConnect() {
        dxManualOff = false
        startDx()
    }

    /** The list is on the screen: connected (again, if the connection had been let go). */
    fun dxShown() {
        dxStopJob?.cancel()
        if (!dxManualOff) startDx()
    }

    /** The list has left the screen (a card from a spot, the settings, the log): the connection lingers. */
    fun dxHidden() {
        lingerDx()
    }

    private fun startDx() {
        if (dxClient != null) return
        val login = dxConfig.login.ifBlank { settings.myCall }.trim().uppercase()
        if (login.isBlank()) {
            dxStatus = DxStatus.Failed(tr("Укажите свой позывной в настройках: с ним входят в кластер"))
            return
        }
        dxClient = ru.r3xed.qsolog.data.DxClusterGroup(
            login,
            onStatus = { st -> scope.launch { if (dxClient != null || st == DxStatus.Off) dxStatus = st } },
            onSpot = { s -> scope.launch { val was = dxSpots; dxSpots = DxCluster.merge(dxSpots, s, keepMs = dxConfig.keepMinutes * 60_000L); alertSpot(s); tciSpots(was, s) } },
            onLine = { l -> scope.launch { dxLines = (dxLines + l).takeLast(200) } },
        ).also { it.start(dxConfig) }
    }

    private fun stopDx() {
        dxClient?.let { c -> dxClient = null; c.stop() }
        dxStatus = DxStatus.Off
    }

    /** Away from the list the connection stays a few minutes: a contact from a spot and back finds it still going. */
    private fun lingerDx() {
        dxStopJob?.cancel()
        dxStopJob = scope.launch {
            delay(5 * 60_000L)
            // Notifications keep the connection going.
            if (pane != Pane.DxCluster && !dxWindowOpen && !bandmapOpen && !dxAlerts.enabled) stopDx()
        }
    }

    /** A command to the node (sh/dx, set/filter…); false when not connected. */
    fun dxSend(line: String): Boolean {
        if (line.isBlank()) return false
        dxLines = (dxLines + "> " + line.trim()).takeLast(200)
        return dxClient?.send(line) ?: false
    }

    /** "Свой спот": DX <kHz> <call> <comment>. */
    fun dxSpot(call: String, khz: String, comment: String): Boolean {
        val k = khz.replace(',', '.').trim().toDoubleOrNull()?.let { if (it < 1000) it * 1000 else it } ?: return false
        val c = call.trim().uppercase()
        if (c.length < 3) return false
        return dxSend("DX " + String.format(java.util.Locale.ROOT, "%.1f", k) + " " + c + " " + comment.trim())
    }

    /**
     * A tap on a spot: the new card for that station, its frequency, band and mode, and (with [tune] and CAT) the radio
     * there too. Closing or saving the card comes back to the list.
     */
    fun workSpot(s: DxSpot, tune: Boolean = true) {
        // From the cluster's pane closing the card goes back to it; from its own window or the bandmap — to the log.
        val fromList = pane == Pane.DxCluster && !dxWindowOpen
        if (form.call != s.call) markCall()
        ownMarks = ownMarks.filterNot { it.call == s.call && it.hz == s.hz }
        newQso()
        editReturn = if (fromList) Pane.DxCluster else Pane.Empty
        val mhz = String.format(java.util.Locale.ROOT, "%.4f", s.khz / 1000).trimEnd('0').trimEnd('.')
        setFreq(mhz)
        s.mode.takeIf { it in MODES && it != form.mode }?.let { form = withMode(form, it) }
        setCall(s.call)
        if (tune && dxConfig.tune && rigControllable) {
            rigTune(s.hz)
            callHz = s.hz
            CatModes.toRadio(s.mode, s.hz)?.let(::rigSend)
            say(tr("Трансивер: %s %s", String.format(java.util.Locale.ROOT, "%.1f", s.khz), s.mode))
        }
    }

    /** The radio takes commands: CAT is on and the radio answers. */
    val rigControllable: Boolean get() = catRig != null

    /** The new card's band and mode chips (and "14025" typed as the callsign) tune the radio too. */
    private fun controlsRig(): Boolean =
        catConfig.control && rigControllable && (pane == Pane.Edit || pane == Pane.Contest) && form.isNew

    var tuneStep by mutableStateOf(prefs.tuneStep); private set

    fun changeTuneStep(hz: Int) {
        tuneStep = hz
        prefs.tuneStep = hz
    }

    /** Where the radio was on each band: a band picked again goes back there. */
    private val bandMemory: MutableMap<String, Long> = prefs.bandMemory.split(',').mapNotNull { p ->
        val (b, f) = p.split('=').takeIf { it.size == 2 } ?: return@mapNotNull null
        f.toLongOrNull()?.let { b to it }
    }.toMap().toMutableMap()
    private var saveBandJob: Job? = null

    private fun rememberBand(r: RigState) {
        val hz = r.freqHz ?: return
        val band = bandForFreq(hz / 1e6) ?: return
        if (bandMemory[band] == hz) return
        bandMemory[band] = hz
        // Saved once the dial rests for a moment, not on every step of it.
        saveBandJob?.cancel()
        saveBandJob = scope.launch {
            delay(2000)
            prefs.bandMemory = bandMemory.entries.joinToString(",") { "${it.key}=${it.value}" }
        }
    }

    /**
     * Until then the card does not take the radio's state: an answer to a poll sent before the command would bring the
     * old frequency back for a moment.
     */
    private var rigHoldUntil = 0L

    fun rigTune(hz: Long) {
        if (hz <= 0) return
        catSession?.send(CatCommand.Freq(hz))
        rigHoldUntil = System.currentTimeMillis() + RIG_HOLD_MS
    }

    fun rigVolume(pct: Int) { catSession?.send(CatCommand.Af(pct)) }

    private fun rigSend(m: RadioMode) {
        catSession?.send(CatCommand.Mode(m))
        rigHoldUntil = System.currentTimeMillis() + RIG_HOLD_MS
    }

    /** The radio goes to [band]: where it was last on it, or the calling frequency of the mode it is in. Returns the frequency. */
    fun rigBand(band: String): Long? {
        val logMode = catRig?.radioMode?.let { CatModes.toLog(it, form.mode) } ?: form.mode
        val hz = bandMemory[band] ?: BandPlan.freq(band, logMode) ?: return null
        rigTune(hz)
        // LSB below 10 MHz, USB above: SSB is set again for the new band.
        if (logMode == "SSB") CatModes.toRadio("SSB", hz)?.let(::rigSend)
        return hz
    }

    /**
     * The radio goes to the log's [mode]. A digital mode away from its frequencies (FT8 picked on 14.200) also moves the
     * radio to the mode's calling frequency on that band; that frequency is returned.
     */
    fun rigMode(mode: String): Long? {
        val hz = catRig?.freqHz
        val band = hz?.let { bandForFreq(it / 1e6) }
        val target = band?.let { BandPlan.freq(it, mode) }
        val move = mode in setOf("FT8", "FT4") && target != null && hz != null && kotlin.math.abs(hz - target) > 3_000
        if (move) rigTune(target!!)
        CatModes.toRadio(mode, if (move) target else hz)?.let(::rigSend)
        return if (move) target else null
    }

    /**
     * The card has just sent its band, mode or frequency to the radio: it keeps following the radio (the field changed
     * by the user is not "changed by hand" for it), without taking the radio's old state back in the meantime.
     */
    private fun catTrackCard() {
        val f = form
        if (catWrote != null) catWrote = CatWrote(f.freq, f.band, f.mode, f.rstSent)
    }

    // ---------- telegraph: F1–F8 on the DTR or RTS line of a COM port ----------

    var cwConfig by mutableStateOf(prefs.cw); private set
    var cwState by mutableStateOf<CwState>(CwState.Idle); private set
    private var keyer: ru.r3xed.qsolog.cw.CwSender? = null

    fun changeCw(c: CwConfig) {
        val old = cwConfig
        cwConfig = c
        prefs.cw = c
        keyer?.wpm = c.wpm
        // The beep's loudness and pitch change while it plays: no new keyer for them.
        cwTone?.let { it.volume = c.sidetoneVolume; it.hz = c.sidetoneHz }
        if (c.copy(wpm = old.wpm, messages = old.messages, contestMessages = old.contestMessages, names = old.names, contestNames = old.contestNames, sidetoneVolume = old.sidetoneVolume, sidetoneHz = old.sidetoneHz) != old) restartCw()
        // The hand keyer counts its dots from the speed: a new speed, a new keyer at the next key.
        else if (c.wpm != old.wpm) closeCwHand(keepTape = true)
    }

    fun restartCw() {
        keyer?.close()
        keyer = null
        cwState = CwState.Idle
        val c = cwConfig
        if (!c.enabled) return
        lateinit var k: ru.r3xed.qsolog.cw.CwSender
        val onState = { st: CwState -> scope.launch { if (keyer === k) cwState = st }; Unit }
        // cwdaemon on another computer keys its radio; otherwise a line of the adapter here.
        // The speaker beeps along when asked: with each key of the line here, or with a copy of cwdaemon's texts.
        val tone = if (c.sidetone) ru.r3xed.qsolog.ui.CwSidetone(c.sidetoneHz, c.sidetoneVolume) else null
        cwTone = tone
        val onKey = { down: Boolean -> tone?.key(down); Unit }
        k = if (c.via == ru.r3xed.qsolog.cw.CwVia.TCI) {
            // The SDR keys itself from the text; the speaker here beeps along only when asked.
            val tci = ru.r3xed.qsolog.cat.TciCw(::rigRaw, onState, c.wpm)
            if (tone == null) tci else ru.r3xed.qsolog.cw.MirroredSender(tci, CwKeyer({ ru.r3xed.qsolog.cw.NoLine }, {}, c.wpm, onKey = onKey))
        } else if (c.via == ru.r3xed.qsolog.cw.CwVia.CWDAEMON) {
            val daemon = ru.r3xed.qsolog.cw.CwDaemon(c.daemon, onState, c.wpm)
            if (tone == null) daemon else ru.r3xed.qsolog.cw.MirroredSender(daemon, CwKeyer({ ru.r3xed.qsolog.cw.NoLine }, {}, c.wpm, onKey = onKey))
        } else CwKeyer({ CatDesktop.openKeyLine(c) }, onState, c.wpm, c.ptt, onKey, c.pttLeadMs, c.pttTailMs, ::logCwTiming)
        keyer = k
        closeCwHand(keepTape = true)
        // The letters waiting were the old keyer's.
        if (cwLiveOpen) { cwLiveLine.clear(); cwLiveText = "" }
    }

    /**
     * How exactly each message was keyed, into cw-timing.txt of the data folder: what a tester sends when the keying is
     * not crisp. The file keeps about the last 200 KB.
     */
    private fun logCwTiming(line: String) {
        val f = cwTimingFile
        if (f.length() > 200_000) f.writeText(f.readLines().takeLast(500).joinToString("\n", postfix = "\n"))
        f.appendText("${System.getProperty("os.name")} ${catOrKeyPort()}: $line\n")
    }

    private fun catOrKeyPort() = cwConfig.device.ifBlank { "?" }

    val cwTimingFile: java.io.File get() = java.io.File(AppDirs.data, "cw-timing.txt")

    /** Opens cw-timing.txt (or its folder, when nothing has been sent yet). */
    fun openCwTiming() {
        val f = cwTimingFile.takeIf { it.exists() } ?: AppDirs.data
        runCatching { java.awt.Desktop.getDesktop().open(f) }.onFailure { say(f.absolutePath) }
    }

    /** The speaker's beep of the telegraph; null when switched off. */
    private var cwTone: ru.r3xed.qsolog.ui.CwSidetone? = null

    // ---------- the telegraph by hand: keys of an external keyboard as a straight key or paddles ----------

    /** What was keyed by hand in this card, as letters (the CW bar shows it). */
    private var cwTape = ""

    /** The hand keyer, made at the first key of the card in CW (see [cwHandKey]). */
    private var cwHand: ru.r3xed.qsolog.cw.CwHand? = null

    /** Where the card's keys are kept: with the Morse trainer's settings, under their own names. */
    private val cwKeyStore = object : ru.r3xed.qsolog.morse.MorseStore {
            private val p = java.util.prefs.Preferences.userRoot().node("ru/r3xed/qsolog/morse")
            override fun get(key: String): String? = p.get(key, null)
            override fun put(key: String, value: String) = p.put(key, value)
        }

    private val CW_KEYS = "cw_keys_"

    private fun openCwHand(): ru.r3xed.qsolog.cw.CwHand? {
        closeCwHand(keepTape = true)
        val c = cwConfig
        if (c.keyMode == ru.r3xed.qsolog.cw.CwKeyMode.OFF) return null
        val k = keyer ?: return null
        return ru.r3xed.qsolog.cw.CwHand(
            c.keyMode.keyType, c.wpm,
            keyDown = { down -> keyer?.hand(down) ?: false },
            // cwdaemon cannot be keyed by hand: the keyed letters go to it as text (to the daemon only, the speaker already beeped).
            onText = { t -> ((k as? ru.r3xed.qsolog.cw.MirroredSender)?.main ?: k).send(t) },
            onTone = { down -> if (k !is CwKeyer) cwTone?.key(down) },
        ).also { cwHand = it }
    }

    fun closeCwHand(keepTape: Boolean = false) {
        cwHand?.let { h -> cwTape = if (keepTape) (cwTape + h.text()).takeLast(200) else "" }
        if (!keepTape) cwTape = ""
        cwHand?.close()
        cwHand = null
    }

    /** The external keyboard's keys of the card in CW: dot, dash and straight key (CW settings, «Назначить»). */
    var cwKeys by mutableStateOf(ru.r3xed.qsolog.morse.MorseKeyMap.load(cwKeyStore, ru.r3xed.qsolog.ui.defaultCwKeyMap(), CW_KEYS)); private set

    /** The role waiting for a key in the settings (1 dot, 2 dash, 0 straight); null — none. */
    var cwLearn by mutableStateOf<Int?>(null)

    private fun saveCwKeys(m: ru.r3xed.qsolog.morse.MorseKeyMap) {
        cwKeys = m
        m.save(cwKeyStore, CW_KEYS)
    }

    /** «Очистить» of one role: no key for it. */
    fun clearCwKeys(role: Int) = saveCwKeys(
        when (role) {
            0 -> cwKeys.copy(straight = emptySet())
            1 -> cwKeys.copy(dot = emptySet())
            else -> cwKeys.copy(dah = emptySet())
        },
    )

    fun resetCwKeys() {
        cwLearn = null
        saveCwKeys(ru.r3xed.qsolog.ui.defaultCwKeyMap())
    }

    /** The letters keyed by hand in this card so far. */
    fun cwTapeNow(): String = (cwTape + (cwHand?.text() ?: "")).takeLast(200)

    /**
     * A key of an external keyboard ([id] — the platform's key code) while the card is in CW and the hand keyer is on:
     * the dot or dash paddle, or the straight key. True when it was taken (it then types nothing). Space always types.
     */
    fun cwHandKey(id: String, down: Boolean, repeat: Boolean): Boolean {
        // «Назначить» in the settings: the next key pressed becomes the role's.
        cwLearn?.let { role ->
            if (down && !repeat) {
                cwLearn = null
                saveCwKeys(cwKeys.withCardKey(id, role))
            }
            return true
        }
        val c = cwConfig
        if (!cwActive || c.keyMode == ru.r3xed.qsolog.cw.CwKeyMode.OFF || id == "${androidx.compose.ui.input.key.Key.Spacebar.keyCode}") return false
        val k = cwKeys
        // The straight key and the paddles have keys of their own: one key may be in both.
        val role = if (c.keyMode == ru.r3xed.qsolog.cw.CwKeyMode.STRAIGHT) (if (id in k.straight) 0 else -1)
        else if (id in k.dot) 1 else if (id in k.dah) 2 else -1
        if (role < 0) return false
        if (repeat) return true
        val h = cwHand ?: openCwHand() ?: return false
        h.press(role, down)
        return true
    }

    fun stopCw() {
        keyer?.stop()
    }

    fun closeCw() {
        keyer?.close()
        keyer = null
    }

    /** The card is in CW and the key line is on: F1–F8 send the messages. */
    val cwActive: Boolean
        get() = cwConfig.enabled && form.mode == "CW" && (pane == Pane.Edit || pane == Pane.Contest)

    /** The messages F1–F8 in use: the contest set while the contest mode is open, the everyday one otherwise. */
    val cwNames: List<String> get() = cwConfig.namesFor(pane == Pane.Contest)
    val cwMessages: List<String> get() = cwConfig.messagesFor(pane == Pane.Contest)

    fun cwText(i: Int): String {
        val f = form
        return CwMacros.expand(
            cwMessages.getOrNull(i).orEmpty(), settings.myCall.trim(), f.call, f.rstSent,
            f.adif[ContestMode.SENT].orEmpty(), f.name.substringBefore(' '), settings.myLocator.trim(),
        )
    }

    fun sendCw(i: Int) {
        val text = cwText(i)
        if (text.isBlank()) return
        keyer?.send(text) ?: say(tr("Телеграф выключен: включите его в настройках"))
    }

    /** "Проверить" in the settings: VVV at the set speed. */
    fun testCw() {
        keyer?.send("VVV") ?: say(tr("Сначала включите передачу телеграфом"))
    }

    val cwSending: Boolean get() = cwState is CwState.Sending

    fun changeCwSpeed(delta: Int) {
        changeCw(cwConfig.copy(wpm = (cwConfig.wpm + delta).coerceIn(CwConfig.MIN_WPM, CwConfig.MAX_WPM)))
    }

    /** The telegraph keys of the card: true when [c] was one of them and has been done. */
    fun cwKey(c: Chord?): Boolean {
        if (!cwActive || c == null) return false
        when {
            // Esc with the live line open: the sending stops, the waiting letters go, the line closes.
            KeyMap.hit(KeyAction.CW_STOP, c) && cwLiveOpen -> closeCwLive(stop = true)
            KeyMap.hit(KeyAction.CW_STOP, c) -> if (cwSending) stopCw() else return false
            KeyMap.hit(KeyAction.CW_LIVE, c) -> toggleCwLive()
            KeyMap.hit(KeyAction.CW_FASTER, c) -> changeCwSpeed(2)
            KeyMap.hit(KeyAction.CW_SLOWER, c) -> changeCwSpeed(-2)
            else -> {
                val a = KeyAction.entries.firstOrNull { it.cwMessage >= 0 && KeyMap.hit(it, c) } ?: return false
                sendCw(a.cwMessage)
            }
        }
        return true
    }

    // ---------- the live line: typed letters go on the air at once (GitHub #13) ----------

    private val cwLiveLine = ru.r3xed.qsolog.cw.CwLiveLine { keyer }

    /** The live line is open under the CW bar. */
    var cwLiveOpen by mutableStateOf(false); private set

    /** The line as shown; its first [cwLiveSent] characters are on the air. */
    var cwLiveText by mutableStateOf(""); private set

    fun cwLiveSent(): Int = cwLiveLine.sent()

    fun openCwLive() {
        if (!cwActive) return
        if (keyer == null) return say(tr("Телеграф выключен: включите его в настройках"))
        cwLiveOpen = true
    }

    /** The line closes; [stop] (Esc, the stop button) also cuts what is going out, otherwise only the typed letters waiting go. */
    fun closeCwLive(stop: Boolean = false) {
        if (stop) stopCw()
        cwLiveLine.clear()
        cwLiveText = ""
        cwLiveOpen = false
    }

    fun toggleCwLive() = if (cwLiveOpen) closeCwLive() else openCwLive()

    /**
     * A key while the live line is open: a character goes out, Backspace takes the last waiting one back. True when it
     * was taken.
     */
    fun cwLiveKey(ch: Char?, backspace: Boolean): Boolean {
        if (!cwLiveOpen || !cwActive) return false
        if (backspace) cwLiveLine.back() else if (ch != null) cwLiveLine.key(ch) else return false
        cwLiveText = cwLiveLine.text
        return true
    }

    // ---------- 2.9.1: log filters, backups, activation, QSL, awards, cluster alerts, solar data, palette ----------

    /** "Фильтр": not yet sent to an online logbook, the paper QSL queue, one band or mode (on top of search and station). */
    var logFilter by mutableStateOf(ru.r3xed.qsolog.data.LogFilter()); private set

    fun changeLogFilter(f: ru.r3xed.qsolog.data.LogFilter) {
        logFilter = f.copy(name = "", query = "", station = null)
        filterLog()
    }

    /** "Мои фильтры": the search, the station and the filter saved under a name. */
    var savedFilters by mutableStateOf(ru.r3xed.qsolog.data.LogFilters.decode(prefs.text("log_filters"))); private set

    fun saveCurrentFilter(name: String) {
        val n = name.trim().ifBlank { return }
        val f = logFilter.copy(name = n, query = query.trim(), station = stationFilter)
        savedFilters = savedFilters.filter { it.name != n } + f
        prefs.putText("log_filters", ru.r3xed.qsolog.data.LogFilters.encode(savedFilters))
        say(tr("Фильтр «%s» сохранён", n))
    }

    fun applySavedFilter(f: ru.r3xed.qsolog.data.LogFilter) {
        logFilter = f.copy(name = "", query = "", station = null)
        stationFilter = f.station?.takeIf { it in stationCalls }
        query = f.query
        filterLog()
    }

    fun deleteSavedFilter(name: String) {
        savedFilters = savedFilters.filter { it.name != name }
        prefs.putText("log_filters", ru.r3xed.qsolog.data.LogFilters.encode(savedFilters))
    }

    /** The compact log's second line: which parts it shows (name and QTH, distance, RST, frequency). */
    var compactColumns by mutableStateOf(prefs.text("compact_cols", "name,km,rst,freq").split(',').filter { it.isNotBlank() }.toSet()); private set

    fun toggleCompactColumn(c: String) {
        compactColumns = if (c in compactColumns) compactColumns - c else compactColumns + c
        prefs.putText("compact_cols", compactColumns.joinToString(","))
    }

    /** "Автокопия журнала": the period, when the last copy was made, and the folder (the data folder's "backups"). */
    var backupPeriod by mutableStateOf(ru.r3xed.qsolog.data.BackupPeriod.of(prefs.text("backup_period", "WEEKLY"))); private set
    var backupLast by mutableStateOf(prefs.text("backup_last", "0").toLongOrNull() ?: 0L); private set
    val backupDir: File get() = File(AppDirs.data, "backups").apply { mkdirs() }

    /** A second folder for the copies, picked by the user (a flash drive, a cloud's folder); blank — only the program's own. */
    var backupExtra by mutableStateOf(prefs.text("backup_folder")); private set
    /** Why the last copy did not reach [backupExtra]; blank — it did. */
    var backupProblem by mutableStateOf(prefs.text("backup_problem")); private set

    private fun noteBackupProblem(text: String) {
        backupProblem = text
        prefs.putText("backup_problem", text)
    }

    fun changeBackupPeriod(p: ru.r3xed.qsolog.data.BackupPeriod) {
        backupPeriod = p
        prefs.putText("backup_period", p.name)
        checkBackup()
    }

    /** The whole log as UTF-8 ADIF into the backup folder; the newest copies stay (Backups.KEEP). */
    fun backupNow(auto: Boolean = false) {
        scope.launch {
            val msg = try {
                val name = withContext(Dispatchers.IO) {
                    val all = db.all()
                    if (auto && all.isEmpty()) return@withContext null
                    writeBackup(all)
                } ?: return@launch
                backupLast = System.currentTimeMillis()
                prefs.putText("backup_last", backupLast.toString())
                // The program's own folder has it by now; the picked one may be away (a flash drive taken out).
                val extra = withContext(Dispatchers.IO) { copyToExtra(name) }
                noteBackupProblem(extra.orEmpty())
                if (extra != null) { say(extra); return@launch }
                tr("Копия журнала сохранена: %s", name)
            } catch (e: Exception) {
                tr("Не удалось сохранить копию журнала: %s", e.message ?: e.javaClass.simpleName).also { noteBackupProblem(it); if (auto) say(it) }
            }
            if (!auto) say(msg)
        }
    }

    private fun writeBackup(all: List<Qso> = db.all()): String {
        val n = ru.r3xed.qsolog.data.Backups.fileName()
        File(backupDir, n).outputStream().use { ru.r3xed.qsolog.data.Adif.export(all, it, Charsets.UTF_8, program = "QSO-LOG", version = APP_VERSION) }
        ru.r3xed.qsolog.data.Backups.excess(backupDir.list()?.toList().orEmpty()).forEach { File(backupDir, it).delete() }
        return n
    }

    /** "Папка для копий": null — only the program's own folder. */
    fun pickBackupFolder(dir: File?) {
        backupExtra = dir?.absolutePath.orEmpty()
        prefs.putText("backup_folder", backupExtra)
        noteBackupProblem("")
        if (dir != null) backupNow()
    }
    val backupExtraName: String get() = backupExtra

    /** The copy [name] into the picked folder, the old ones there away; what went wrong, or null. A missing folder is not made anew: the drive is out. */
    private fun copyToExtra(name: String): String? {
        if (backupExtra.isBlank()) return null
        return try {
            val dir = File(backupExtra)
            if (!dir.isDirectory) error(tr("папка недоступна"))
            File(backupDir, name).copyTo(File(dir, name), overwrite = true)
            ru.r3xed.qsolog.data.Backups.excess(dir.list()?.toList().orEmpty()).forEach { File(dir, it).delete() }
            null
        } catch (e: Exception) {
            tr("Копия журнала не попала в выбранную папку: %s", e.message ?: e.javaClass.simpleName)
        }
    }

    /** Copies in the folder, newest first. */
    fun backupFiles(): List<File> = backupDir.listFiles()?.filter { ru.r3xed.qsolog.data.Backups.isBackup(it.name) }?.sortedByDescending { it.name }.orEmpty()

    /** "Восстановить из копии": the contacts the log does not have are added, the ones it has stay as they are. */
    fun restoreBackup(f: File) {
        scope.launch {
            val bytes = withContext(Dispatchers.IO) { runCatching { f.readBytes() } }
            bytes.onSuccess { importAdif(it, Charsets.UTF_8) }.onFailure { say(tr("Не удалось прочитать файл: %s", it.message)) }
        }
    }

    fun checkBackup() {
        if (ru.r3xed.qsolog.data.Backups.overdue(backupPeriod, backupLast) && allQsos.isNotEmpty()) say(tr("Копии журнала давно не было, делаю сейчас"))
        if (ru.r3xed.qsolog.data.Backups.due(backupPeriod, backupLast)) backupNow(auto = true)
        // Nothing is due, yet the picked folder did not get the last copy: once more.
        else if (backupProblem.isNotBlank() && backupExtra.isNotBlank()) backupNow(auto = true)
    }

    fun openBackupFolder() {
        runCatching { java.awt.Desktop.getDesktop().open(backupDir) }.onFailure { say(backupDir.absolutePath) }
    }

    /** "Выезд": the activation in progress, or null. New contacts get its fields; the log shows a banner. */
    var activation by mutableStateOf(ru.r3xed.qsolog.data.Activation.decode(prefs.text("activation"))); private set
    val activationCount: Int get() = activation?.let { a -> allQsos.count(a::owns) } ?: 0

    fun startActivation(program: ru.r3xed.qsolog.data.ActivationProgram, reference: String, sigName: String = "") {
        val a = ru.r3xed.qsolog.data.Activation(java.util.UUID.randomUUID().toString(), program, reference.trim().uppercase(), System.currentTimeMillis(), sigName.trim())
        activation = a
        prefs.putText("activation", a.encode())
        say(tr("Активация %s начата: новые связи получат её поля", a.title))
    }

    /** Ends the activation; with [export] its contacts are picked and the ADIF export opens. */
    fun stopActivation(export: Boolean) {
        val a = activation ?: return
        activation = null
        prefs.putText("activation", "")
        if (export) {
            val ids = allQsos.filter(a::owns).map { it.id }.toSet()
            if (ids.isEmpty()) { say(tr("В активации %s нет связей", a.title)); return }
            selected = ids
            pane = Pane.Empty
            openExport(ExportFormat.ADIF, selectedOnly = true)
        }
    }

    /** QSL labels of the picked contacts: an HTML page opened in the browser, which prints it. */
    fun printQslLabels() {
        val list = allQsos.filter { it.id in selected }
        if (list.isEmpty()) return
        scope.launch {
            val f = withContext(Dispatchers.IO) {
                File(AppDirs.data, "qsl-labels.html").apply { writeText(ru.r3xed.qsolog.data.QslLabels.html(list, settings.myCall)) }
            }
            runCatching { java.awt.Desktop.getDesktop().browse(f.toURI()) }.onFailure { say(f.absolutePath) }
            say(tr("Наклейки открыты в браузере: напечатайте страницу (A4, 3 × 8, масштаб 100%)"))
        }
    }

    /** The picked contacts get "QSL отправлена" (after the labels are printed). */
    fun markQslSent() {
        val list = allQsos.filter { it.id in selected && !it.qslSent }
        scope.launch {
            withContext(Dispatchers.IO) { list.forEach { db.save(it.copy(qslSent = true, updatedAt = System.currentTimeMillis())) } }
            clearSelection()
            reload()
            say(tr("QSL отмечены отправленными: %s", list.size))
        }
    }

    fun openAwards() {
        pane = Pane.Awards
    }

    /** Solar flux, sunspots, A and K from hamqsl.com: asked for the status bar, the dashboard and the map, hourly. */
    var solar by mutableStateOf<ru.r3xed.qsolog.data.SolarData?>(null); private set
    private var solarAt = 0L

    fun refreshSolar() {
        if (System.currentTimeMillis() - solarAt < 3_600_000L) return
        solarAt = System.currentTimeMillis()
        scope.launch {
            solar = runCatching { ru.r3xed.qsolog.data.SolarData.fetch(USER_AGENT) }.getOrNull() ?: solar
            if (solar == null) solarAt = 0L
        }
    }

    /** "Прохождение": what the services say, kept while the app runs; each part is asked again after its period. */
    var prop by mutableStateOf(ru.r3xed.qsolog.data.PropagationData()); private set
    var propLoading by mutableStateOf(false); private set

    fun refreshPropagation(parts: Set<String> = ru.r3xed.qsolog.data.Propagation.PERIOD.keys, force: Boolean = false) {
        if (propLoading) return
        propLoading = true
        scope.launch {
            prop = ru.r3xed.qsolog.data.Propagation.refresh(prop, USER_AGENT, settings.myCall, settings.myLocator, parts, force)
            prop.solar?.let { solar = it }
            propLoading = false
        }
    }

    fun openPropagation() {
        pane = Pane.Propagation
    }

    // ---------- satellites ----------

    private val satDir get() = java.io.File(AppDirs.data, "satellites")
    var satPasses by mutableStateOf<List<ru.r3xed.qsolog.data.SatPass>>(emptyList()); private set
    /** When the orbits in use were fetched, 0 — there are none yet. */
    var satOrbitsAt by mutableStateOf(0L); private set
    var satLoading by mutableStateOf(false); private set
    var satError by mutableStateOf<String?>(null); private set
    /** All satellites of the catalogue, not only those one works through; and the least height of a pass, degrees. */
    var satAll by mutableStateOf(prefs.text("sat_all") == "true"); private set
    var satMinEl by mutableStateOf(prefs.text("sat_min").toIntOrNull() ?: 5); private set
    var satPick by mutableStateOf<ru.r3xed.qsolog.data.SatPass?>(null); private set
    /** The picked satellite's frequencies; null — being asked for. */
    var satTx by mutableStateOf<List<ru.r3xed.qsolog.data.SatTransmitter>?>(null); private set
    var satTxError by mutableStateOf(false); private set
    var satTxPick by mutableStateOf(0)
    /** The satellite whose track is drawn on the QSO map. */
    var mapSatellite by mutableStateOf<ru.r3xed.qsolog.data.Satellite?>(null)
    private var satJob: Job? = null
    private var satTxJob: Job? = null

    fun openSatellites() { pane = Pane.Satellites }

    fun changeSatFilter(all: Boolean = satAll, minEl: Int = satMinEl) {
        satAll = all; satMinEl = minEl
        prefs.putText("sat_all", all.toString()); prefs.putText("sat_min", minEl.toString())
        refreshSatellites()
    }

    /** The passes of the next day from the kept orbits at once, then again if newer orbits came. */
    fun refreshSatellites() {
        val qth = settings.myPosition ?: return
        satJob?.cancel()
        satJob = scope.launch {
            satLoading = true
            try {
                suspend fun show() {
                    val all = satAll; val min = satMinEl
                    val (at, list) = withContext(Dispatchers.Default) {
                        val (sats, at) = ru.r3xed.qsolog.data.Satellites.kept(satDir)
                        (if (sats.isEmpty()) 0L else at) to ru.r3xed.qsolog.data.Satellites.passes(sats.filter { all || it.working }, qth, System.currentTimeMillis(), minEl = min.toDouble())
                    }
                    satOrbitsAt = at
                    satPasses = list
                    // The same pass stays picked over a new count.
                    satPick?.let { was -> satPick = list.firstOrNull { it.sat.norad == was.sat.norad && kotlin.math.abs(it.top - was.top) < 600_000 } }
                    if (satPick == null) list.firstOrNull()?.let { if (true) pickSatPass(it) }
                }
                show()
                try {
                    if (withContext(Dispatchers.IO) { ru.r3xed.qsolog.data.Satellites.refresh(satDir, USER_AGENT) }) show()
                    satError = null
                } catch (e: kotlinx.coroutines.CancellationException) { throw e
                } catch (e: Exception) { satError = e.message ?: e.javaClass.simpleName }
            } finally {
                satLoading = false
            }
        }
    }

    fun pickSatPass(p: ru.r3xed.qsolog.data.SatPass?) {
        val same = p != null && p.sat.norad == satPick?.sat?.norad && satTx != null && !satTxError
        satPick = p
        if (same) return
        satTx = null; satTxError = false; satTxPick = 0
        satTxJob?.cancel()
        if (p != null) satTxJob = scope.launch {
            val r = withContext(Dispatchers.IO) { runCatching { ru.r3xed.qsolog.data.Satellites.transmitters(satDir, p.sat.norad, USER_AGENT) } }
            satTx = r.getOrDefault(emptyList())
            satTxError = r.isFailure
        }
    }

    /** A new card for a contact through the picked satellite. CAT does not follow on it: the radio shows only one of the two frequencies. */
    fun newSatQso() {
        val p = satPick ?: return
        newQso()
        catWrote = null
        val c = ru.r3xed.qsolog.data.Satellites.card(p.sat, satTx?.getOrNull(satTxPick)?.takeIf { it.twoWay }, form.mode)
        c.mode?.let { form = withMode(form, it) }
        form = form.copy(freq = c.freqMhz, band = c.band.ifEmpty { form.band }, adif = form.adif + c.adif, bandRxFollows = "BAND_RX" !in c.adif, freqRxFollows = "FREQ_RX" !in c.adif)
        formOriginal = form
        editReturn = Pane.Satellites
    }

    fun satOnMap() {
        mapSatellite = satPick?.sat
        openMap()
    }

    /** A beacon of NCDXF: the radio to its frequency, CW. */
    fun tuneBeacon(khz: Double) {
        if (!rigControllable) return
        val hz = Math.round(khz * 1000)
        rigTune(hz)
        ru.r3xed.qsolog.cat.CatModes.toRadio("CW", hz)?.let(::rigSend)
        say(tr("Трансивер: %s CW", String.format(java.util.Locale.ROOT, "%.1f", khz)))
    }

    /** The QSO map's layers of the conditions: MUF of the ionosondes, D-RAP absorption, the aurora, who heard me. */
    var mapLayers by mutableStateOf(prefs.text("map_layers").split(',').filter { it.isNotBlank() }.toSet()); private set

    fun toggleMapLayer(l: String) {
        mapLayers = if (l in mapLayers) mapLayers - l else mapLayers + l
        prefs.putText("map_layers", mapLayers.joinToString(","))
        refreshPropagation(MAP_LAYER_SOURCE.getValue(l))
    }

    /** The QSO map: spots of the DX cluster and the grey line on it. */
    var mapSpots by mutableStateOf(prefs.text("map_spots", "true") == "true"); private set
    var mapGreyLine by mutableStateOf(prefs.text("map_grey", "true") == "true"); private set

    /** "Связи" over the QSO map: the log's callsigns on it, and which of them. */
    var mapFilter by mutableStateOf(ru.r3xed.qsolog.data.MapFilter.decode(prefs.text("map_filter"))); private set

    fun changeMapFilter(f: ru.r3xed.qsolog.data.MapFilter) { mapFilter = f; prefs.putText("map_filter", f.encode()) }
    /** The buttons over the QSO map, as the user arranged them. */
    var mapChips by mutableStateOf(ru.r3xed.qsolog.menu.MapChips.decode(prefs.text("ui_map_chips"))); private set

    /** A button taken away leaves its layer off, and the contacts without a filter: there is nothing left to change them with. */
    fun changeMapChips(ids: List<String>) {
        (mapChips - ids.toSet()).forEach { id ->
            when (id) {
                ru.r3xed.qsolog.menu.MapChips.CONTACTS -> changeMapFilter(ru.r3xed.qsolog.data.MapFilter())
                ru.r3xed.qsolog.menu.MapChips.SPOTS -> changeMapSpots(false)
                ru.r3xed.qsolog.menu.MapChips.GREY -> changeMapGreyLine(false)
                else -> if (id in mapLayers) toggleMapLayer(id)
            }
        }
        mapChips = ids
        prefs.putText("ui_map_chips", ru.r3xed.qsolog.menu.MapChips.encode(ids))
    }

    fun changeMapSpots(on: Boolean) { mapSpots = on; prefs.putText("map_spots", on.toString()) }
    fun changeMapGreyLine(on: Boolean) { mapGreyLine = on; prefs.putText("map_grey", on.toString()) }

    /** DX cluster notifications (watch list, new country, region, band): the system's notification by the tray icon. */
    var dxAlerts by mutableStateOf(ru.r3xed.qsolog.data.DxAlertConfig.from(ru.r3xed.qsolog.data.DxAlertConfig.KEYS.associateWith { k -> prefs.text(k).ifEmpty { null } })); private set
    private val dxAlerted = HashMap<String, Long>()
    private var dxAlertIndex: Pair<List<Qso>, ru.r3xed.qsolog.data.DxLogIndex>? = null

    fun changeDxAlerts(c: ru.r3xed.qsolog.data.DxAlertConfig) {
        dxAlerts = c
        c.toMap().forEach { (k, v) -> prefs.putText(k, v) }
        if (c.enabled) dxShown()
    }

    private fun alertSpot(s: ru.r3xed.qsolog.data.DxSpot) {
        val c = dxAlerts
        if (!c.enabled || ru.r3xed.qsolog.data.DxAlerts.isNight(c, java.time.LocalTime.now())) return
        val idx = dxAlertIndex?.takeIf { it.first === allQsos }?.second ?: ru.r3xed.qsolog.data.DxLogIndex(allQsos).also { dxAlertIndex = allQsos to it }
        val why = ru.r3xed.qsolog.data.DxAlerts.reason(s, idx.mark(s), c) ?: return
        val key = s.call.uppercase() + "|" + s.band
        val now = System.currentTimeMillis()
        if ((dxAlerted[key] ?: 0L) > now - c.quietMinutes * 60_000L) return
        dxAlerted[key] = now
        DesktopNotify.show(tr("DX-кластер"), ru.r3xed.qsolog.data.DxAlerts.text(s, why))
    }

    /** "⌘K": the command palette is open. */
    var showPalette by mutableStateOf(false)

    // ---------- online logbooks: LoTW (through TQSL), QRZ.com, Club Log ----------

    var online by mutableStateOf(ru.r3xed.qsolog.data.OnlineConfig()); private set
    private var saveOnlineJob: Job? = null

    fun changeOnline(c: ru.r3xed.qsolog.data.OnlineConfig) {
        val pw = c.lotwP12Password != online.lotwP12Password
        online = c
        if (pw && lotwCert == null) loadLotwCert()
        // The keychain is slow: saved once the typing pauses.
        saveOnlineJob?.cancel()
        saveOnlineJob = scope.launch {
            delay(700)
            withContext(Dispatchers.IO) { prefs.saveOnline(c) }
        }
    }

    /** The upload dialog is open: for [UploadTarget.only] records picked in the log, or the whole log when null. */
    var uploadTarget by mutableStateOf<UploadTarget?>(null); private set

    /** The logbook being uploaded to right now (a spinner in the dialog). */
    var uploading by mutableStateOf<ru.r3xed.qsolog.data.OnlineLog?>(null); private set

    fun openUpload(selectedOnly: Boolean) {
        uploadTarget = UploadTarget(if (selectedOnly) selected else null)
    }

    fun closeUpload() {
        if (uploading == null) uploadTarget = null
    }

    fun uploadCandidates(log: ru.r3xed.qsolog.data.OnlineLog, only: Set<Long>?, onlyNew: Boolean): List<Qso> =
        allQsos.filter { (only == null || it.id in only) && (!onlyNew || !log.isSent(it)) && !ru.r3xed.qsolog.data.Swl.isSwl(it) }

    /** The logbooks this computer can send to now: the table's «Выгрузка» shows what has not gone to them. */
    val connectedLogs: Set<ru.r3xed.qsolog.data.OnlineLog> by androidx.compose.runtime.derivedStateOf { ru.r3xed.qsolog.data.OnlineLog.entries.filter { uploadProblem(it) == null }.toSet() }

    fun uploadProblem(log: ru.r3xed.qsolog.data.OnlineLog): String? =
        if (log == ru.r3xed.qsolog.data.OnlineLog.LOTW) (if (lotwCert != null) null else lotwProblem) else online.problem(log, settings.myCall)

    /** Sends the dialog's contacts to [log]; with [mark] the sent ones get the logbook's mark (date and time) in the card. */
    fun upload(log: ru.r3xed.qsolog.data.OnlineLog, onlyNew: Boolean, mark: Boolean) {
        val target = uploadTarget ?: return
        if (uploading != null) return
        uploadProblem(log)?.let { say(it); return }
        // With certificates LoTW goes per callsign; without one TQSL signs as before.
        if (log == ru.r3xed.qsolog.data.OnlineLog.LOTW && lotwCerts.isNotEmpty()) { uploadLotwCerts(target, onlyNew, mark); return }
        val c = online
        val call = settings.myCall.trim()
        // The account is one callsign's: the LoTW certificate's, the eQSL login, otherwise the station in work.
        val account = when (log) {
            ru.r3xed.qsolog.data.OnlineLog.LOTW -> lotwCert?.callsign ?: call
            ru.r3xed.qsolog.data.OnlineLog.EQSL -> c.eqslUser
            // HAMLOG takes every callsign the user allowed on the site: each contact goes under its own.
            ru.r3xed.qsolog.data.OnlineLog.HAMLOG -> ""
            else -> call
        }
        val (list, otherCall) = ru.r3xed.qsolog.data.UploadCalls.forAccount(uploadCandidates(log, target.only, onlyNew), account)
        if (list.isEmpty()) {
            say(if (otherCall > 0) tr("%s: связи сделаны другим позывным (%s), а учётная запись — %s", log.title, otherCall, account.uppercase()) else tr("Новых связей для %s нет", log.title))
            return
        }
        uploading = log
        scope.launch {
            val r = when (log) {
                ru.r3xed.qsolog.data.OnlineLog.QRZCOM -> ru.r3xed.qsolog.data.OnlineLogs.uploadQrzCom(c.qrzcomKey, list, USER_AGENT)
                ru.r3xed.qsolog.data.OnlineLog.CLUBLOG -> ru.r3xed.qsolog.data.ClubLog(c.clublogToken, call, USER_AGENT).upload(list)
                ru.r3xed.qsolog.data.OnlineLog.EQSL -> ru.r3xed.qsolog.data.OnlineLogs.uploadEqsl(c.eqslUser, c.eqslPassword, c.eqslNickname, list, USER_AGENT)
                ru.r3xed.qsolog.data.OnlineLog.HAMLOG -> hamlog.upload(list, call)
                ru.r3xed.qsolog.data.OnlineLog.LOTW -> lotwCert?.let { cert ->
                    ru.r3xed.qsolog.data.UploadCalls.byLocator(list, settings.myLocator) { loc, part ->
                        ru.r3xed.qsolog.data.Lotw.send(cert, ru.r3xed.qsolog.data.Lotw.Station(loc, c.lotwCqz, c.lotwItuz), part, USER_AGENT)
                    }
                } ?: uploadLotw(list)
            }
            if (mark) withContext(Dispatchers.IO) { r.sent.forEach { db.save(log.mark(it)) } }
            reload()
            uploading = null
            uploadTarget = null
            if (target.only != null && r.error == null) clearSelection()
            say(buildString {
                append(tr("%s: отправлено %s", log.title, r.sent.size))
                if (r.duplicates > 0) append(tr(", уже были там: %s", r.duplicates))
                if (mark && r.sent.isNotEmpty()) append(tr(", отметка поставлена"))
                if (otherCall > 0) append(tr(", пропущено связей другого позывного: %s", otherCall))
                r.error?.let { append(". ").append(it) }
            })
        }
    }

    // ---------- HAMLOG: connected by a code on the site, then each new contact can go at once ----------

    private val hamlog = ru.r3xed.qsolog.data.Hamlog.Session({ prefs.hamlogLink() }, { link ->
        prefs.saveHamlogLink(link)
        // The connection is gone (revoked, expired): the settings show "Подключить" again.
        if (link == null && online.hamlogOn) changeOnline(online.copy(hamlogOn = false, hamlogCalls = ""))
    }, USER_AGENT)

    /** The code shown in the settings while HAMLOG waits for the user's confirmation on the site. */
    var hamlogCode by mutableStateOf<ru.r3xed.qsolog.data.Hamlog.DeviceCode?>(null); private set
    var hamlogBusy by mutableStateOf(false); private set
    private var hamlogJob: Job? = null

    fun connectHamlog() {
        hamlogJob?.cancel()
        hamlogBusy = true
        hamlogJob = scope.launch {
            val d = try {
                ru.r3xed.qsolog.data.Hamlog.start("QSO-LOG " + System.getProperty("os.name").orEmpty(), USER_AGENT)
            } catch (e: Exception) {
                hamlogBusy = false
                say(e.message ?: e.javaClass.simpleName)
                return@launch
            }
            hamlogBusy = false
            hamlogCode = d
            var interval = d.intervalSec
            while (System.currentTimeMillis() < d.expiresAt) {
                delay(interval * 1000L)
                when (val r = ru.r3xed.qsolog.data.Hamlog.poll(d, interval, USER_AGENT)) {
                    is ru.r3xed.qsolog.data.Hamlog.Poll.Wait -> interval = r.intervalSec
                    is ru.r3xed.qsolog.data.Hamlog.Poll.Done -> {
                        withContext(Dispatchers.IO) { prefs.saveHamlogLink(r.link) }
                        changeOnline(online.copy(hamlogOn = true, hamlogCalls = r.link.calls.joinToString(", ")))
                        hamlogCode = null
                        say(tr("HAMLOG подключён: %s", r.link.calls.joinToString(", ").ifBlank { "OK" }))
                        return@launch
                    }
                    is ru.r3xed.qsolog.data.Hamlog.Poll.Failed -> {
                        hamlogCode = null
                        say(r.message)
                        return@launch
                    }
                }
            }
            hamlogCode = null
            say(tr("Код HAMLOG устарел: подключите заново"))
        }
    }

    fun cancelHamlog() {
        hamlogJob?.cancel()
        hamlogCode = null
        hamlogBusy = false
    }

    /** Disconnects on HAMLOG's side too (when it can be reached) and forgets the tokens. */
    fun disconnectHamlog() {
        cancelHamlog()
        changeOnline(online.copy(hamlogOn = false, hamlogCalls = "", hamlogAuto = false))
        prefs.putText(HAMLOG_QUEUE, "")
        scope.launch {
            val access = runCatching { hamlog.access() }.getOrNull()
            if (access != null) ru.r3xed.qsolog.data.Hamlog.revoke(access, USER_AGENT)
            withContext(Dispatchers.IO) { prefs.saveHamlogLink(null) }
        }
        say(tr("HAMLOG отключён"))
    }

    private var hamlogSending = false

    /** New contacts ([ids]) wait in the queue and go when "Отправлять каждую новую связь сразу" is on. */
    private fun queueHamlog(ids: List<Long>) {
        if (!online.hamlogOn || !online.hamlogAuto || ids.isEmpty()) return
        prefs.putText(HAMLOG_QUEUE, (ru.r3xed.qsolog.data.Hamlog.parseQueue(prefs.text(HAMLOG_QUEUE)) + ids).distinct().joinToString(","))
        sendHamlogQueue()
    }

    /** Sends what waits (at start too); a failure keeps the contacts for the next new one, quietly unless it needs the user. */
    fun sendHamlogQueue() {
        if (hamlogSending || !online.hamlogOn || !online.hamlogAuto) return
        val ids = ru.r3xed.qsolog.data.Hamlog.parseQueue(prefs.text(HAMLOG_QUEUE))
        if (ids.isEmpty()) return
        hamlogSending = true
        scope.launch {
            try {
                val r = ru.r3xed.qsolog.data.Hamlog.sendQueue(hamlog, ids, { db.get(it) }, { db.save(it) }, settings.myCall)
                // Contacts queued while this was sending stay too.
                val now = ru.r3xed.qsolog.data.Hamlog.parseQueue(prefs.text(HAMLOG_QUEUE))
                prefs.putText(HAMLOG_QUEUE, (r.left + now.filter { it !in ids }).distinct().joinToString(","))
                if (r.sent > 0) reload()
                if (r.rejected.isNotEmpty() || !online.hamlogOn) say(r.error ?: tr("HAMLOG не принял связи: %s", r.rejected.joinToString(", ") { it.call }))
            } finally {
                hamlogSending = false
            }
        }
    }

    // ---------- eQSL inbox: the cards confirm contacts of the log, the others can be added ----------

    /** The inbox dialog; null when closed. */
    var eqslInbox by mutableStateOf<ru.r3xed.qsolog.data.EqslInbox?>(null); private set

    /** Downloads the inbox and marks the confirmed contacts at once; the cards with no contact wait in the dialog. */
    fun openEqslInbox() {
        if (eqslInbox == ru.r3xed.qsolog.data.EqslInbox.Loading) return
        val c = online
        c.problem(ru.r3xed.qsolog.data.OnlineLog.EQSL, settings.myCall)?.let {
            eqslInbox = ru.r3xed.qsolog.data.EqslInbox.Failed(it, settings = true)
            return
        }
        eqslInbox = ru.r3xed.qsolog.data.EqslInbox.Loading
        scope.launch {
            eqslInbox = try {
                val records = ru.r3xed.qsolog.data.Eqsl.downloadInbox(c.eqslUser, c.eqslPassword, c.eqslNickname, USER_AGENT)
                val m = ru.r3xed.qsolog.data.Eqsl.match(records, allQsos)
                withContext(Dispatchers.IO) { m.confirmed.forEach { db.save(it) } }
                if (m.confirmed.isNotEmpty()) reload()
                ru.r3xed.qsolog.data.EqslInbox.Done(m)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                ru.r3xed.qsolog.data.EqslInbox.Failed(e.message ?: e.javaClass.simpleName)
            }
        }
    }

    fun closeEqslInbox() {
        if (eqslInbox != ru.r3xed.qsolog.data.EqslInbox.Loading) eqslInbox = null
    }

    /** The cards picked in the dialog become contacts of the log (repeats are skipped, as in an import). */
    fun addEqslCards(cards: List<Qso>) {
        eqslInbox = null
        if (cards.isEmpty()) return
        scope.launch {
            val added = withContext(Dispatchers.IO) { db.insertAll(cards.map { it.withDistance(settings.myPosition) }) }
            reload()
            say(tr("Добавлено связей из eQSL: %s", added))
        }
    }

    /** Takes [log]'s mark off the open card (saved with the card), so the contact goes again next time. */
    fun clearUploadMark(log: ru.r3xed.qsolog.data.OnlineLog) {
        form = form.copy(adif = log.unmarkFields(form.adif))
    }

    // ---------- LoTW without TQSL: the callsign certificate signs here ----------

    /** The LoTW certificates, one per callsign (files in the data folder "lotw"; the first one of 2.8 — lotw.p12). */
    var lotwCerts by mutableStateOf<List<ru.r3xed.qsolog.data.LotwCert>>(emptyList()); private set
    /** The certificate of the station in work, or the first one. */
    val lotwCert: ru.r3xed.qsolog.data.LotwCert? get() = lotwCerts.firstOrNull { it.callsign.equals(settings.myCall.trim(), ignoreCase = true) } ?: lotwCerts.firstOrNull()
    private val lotwFile get() = File(AppDirs.data, "lotw.p12")
    private val lotwDir get() = File(AppDirs.data, "lotw").apply { mkdirs() }
    private fun lotwName(call: String) = call.uppercase().replace('/', '_') + ".p12"

    private fun loadLotwCert() {
        val c = online
        scope.launch {
            lotwCerts = withContext(Dispatchers.IO) {
                val legacy = lotwFile.takeIf { it.exists() }?.let { f -> runCatching { ru.r3xed.qsolog.data.Lotw.loadP12(f.readBytes(), c.lotwP12Password) }.getOrNull() }
                val more = lotwDir.listFiles()?.filter { it.name.endsWith(".p12") }?.mapNotNull { f ->
                    val call = f.name.removeSuffix(".p12").replace('_', '/')
                    runCatching { ru.r3xed.qsolog.data.Lotw.loadP12(f.readBytes(), c.lotwPasswordFor(call) ?: c.lotwP12Password) }.getOrNull()
                }.orEmpty()
                (more + listOfNotNull(legacy)).distinctBy { it.callsign.uppercase() }
            }
        }
    }

    /** The .p12 file picked in the settings: checked with the password typed there, then kept as its callsign's certificate. */
    fun importLotwP12(file: File) {
        scope.launch {
            val msg = try {
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                val c = withContext(Dispatchers.Default) { ru.r3xed.qsolog.data.Lotw.loadP12(bytes, online.lotwP12Password) }
                withContext(Dispatchers.IO) { File(lotwDir, lotwName(c.callsign)).writeBytes(bytes) }
                changeOnline(online.withLotwPassword(c.callsign, online.lotwP12Password))
                lotwCerts = lotwCerts.filter { !it.callsign.equals(c.callsign, ignoreCase = true) } + c
                tr("Сертификат LoTW для %s загружен", c.callsign)
            } catch (e: ru.r3xed.qsolog.data.LotwException) {
                e.message.orEmpty()
            } catch (e: Exception) {
                tr("Не удалось прочитать файл: %s", e.message)
            }
            say(msg)
        }
    }

    /** Removes the certificate of [call] (all of them when null). */
    fun forgetLotwCert(call: String? = null) {
        val gone = lotwCerts.filter { call == null || it.callsign.equals(call, ignoreCase = true) }
        gone.forEach { cert ->
            File(lotwDir, lotwName(cert.callsign)).delete()
            changeOnline(online.withLotwPassword(cert.callsign, null))
        }
        if (call == null || runCatching { ru.r3xed.qsolog.data.Lotw.loadP12(lotwFile.readBytes(), online.lotwP12Password).callsign.equals(call, ignoreCase = true) }.getOrDefault(false)) lotwFile.delete()
        lotwCerts = lotwCerts - gone.toSet()
    }

    /** LoTW with a certificate per callsign: each callsign's contacts are signed with its own certificate. */
    private fun uploadLotwCerts(target: UploadTarget, onlyNew: Boolean, mark: Boolean) {
        val c = online
        val (groups, skipped) = ru.r3xed.qsolog.data.UploadCalls.byCertificate(
            uploadCandidates(ru.r3xed.qsolog.data.OnlineLog.LOTW, target.only, onlyNew), lotwCerts.map { it.callsign }, settings.myCall,
        )
        if (groups.isEmpty()) {
            say(if (skipped > 0) tr("LoTW: нет сертификата для позывных этих связей (%s)", skipped) else tr("Новых связей для %s нет", "LoTW"))
            return
        }
        uploading = ru.r3xed.qsolog.data.OnlineLog.LOTW
        scope.launch {
            var sent = 0; var dup = 0
            val errors = mutableListOf<String>()
            for ((call, list) in groups) {
                val cert = lotwCerts.first { it.callsign.equals(call, ignoreCase = true) }
                val r = ru.r3xed.qsolog.data.UploadCalls.byLocator(list, settings.myLocator) { loc, part ->
                    ru.r3xed.qsolog.data.Lotw.send(cert, ru.r3xed.qsolog.data.Lotw.Station(loc, c.lotwCqz, c.lotwItuz), part, USER_AGENT)
                }
                if (mark) withContext(Dispatchers.IO) { r.sent.forEach { db.save(ru.r3xed.qsolog.data.OnlineLog.LOTW.mark(it)) } }
                sent += r.sent.size; dup += r.duplicates
                r.error?.let { errors += "$call: $it" }
            }
            reload()
            uploading = null
            uploadTarget = null
            if (target.only != null && errors.isEmpty()) clearSelection()
            say(buildString {
                append(tr("%s: отправлено %s", "LoTW", sent))
                if (groups.size > 1) append(" (" + groups.keys.joinToString(", ") + ")")
                if (dup > 0) append(tr(", уже были там: %s", dup))
                if (mark && sent > 0) append(tr(", отметка поставлена"))
                if (skipped > 0) append(tr(", пропущено связей другого позывного: %s", skipped))
                if (errors.isNotEmpty()) append(". ").append(errors.joinToString("; "))
            })
        }
    }

    var lotwSyncing by mutableStateOf(false); private set

    /** Downloads LoTW's confirmations since the last time and marks the matching contacts (they turn green in the log). */
    fun syncLotw() {
        if (lotwSyncing) return
        val c = online
        c.lotwSyncProblem?.let { say(it); openSettings(page = SettingsPage.SOURCES); return }
        lotwSyncing = true
        scope.launch {
            val msg = try {
                val since = runCatching { java.time.LocalDate.parse(c.lotwSince).minusDays(1) }.getOrNull()
                val records = ru.r3xed.qsolog.data.Lotw.confirmations(c.lotwUser, c.lotwPassword, since, USER_AGENT)
                val m = ru.r3xed.qsolog.data.Lotw.match(records, allQsos)
                withContext(Dispatchers.IO) { m.confirmed.forEach { db.save(it) } }
                if (m.confirmed.isNotEmpty()) reload()
                changeOnline(online.copy(lotwSince = java.time.LocalDate.now(java.time.ZoneOffset.UTC).toString()))
                ru.r3xed.qsolog.data.Lotw.summary(m)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                e.message ?: e.javaClass.simpleName
            } finally {
                lotwSyncing = false
            }
            say(msg)
        }
    }

    /** LoTW: the contacts are signed and sent by ARRL's TQSL, run in batch mode. */
    private val lotwProblem: String?
        get() = when {
            tqslExecutable() == null -> tr("Не найдена программа TQSL. Установите её с lotw.arrl.org или укажите путь к ней")
            online.lotwLocation.isBlank() -> tr("Укажите Station Location — название места станции из TQSL")
            else -> null
        }

    /** tqsl from the settings, else the usual install places. */
    fun tqslExecutable(): String? = listOfNotNull(
        online.tqslPath.trim().ifBlank { null },
        "/Applications/TrustedQSL/tqsl.app/Contents/MacOS/tqsl",
        "/Applications/tqsl.app/Contents/MacOS/tqsl",
        "C:\\Program Files (x86)\\TrustedQSL\\tqsl.exe",
        "C:\\Program Files\\TrustedQSL\\tqsl.exe",
        "/usr/bin/tqsl", "/usr/local/bin/tqsl", "/opt/homebrew/bin/tqsl",
    ).firstOrNull { java.io.File(it).canExecute() }

    /**
     * `tqsl -d -u -a compliant -x -l LOCATION file`: sign, upload, exit. Exit codes (TQSL manual): 0 — done,
     * 8 — all already in LoTW (or out of the certificate's dates), 9 — some of them; anything else is an error.
     */
    private suspend fun uploadLotw(list: List<Qso>): ru.r3xed.qsolog.data.UploadResult = withContext(Dispatchers.IO) {
        val exe = tqslExecutable() ?: return@withContext ru.r3xed.qsolog.data.UploadResult(emptyList(), 0, lotwProblem)
        val f = java.io.File.createTempFile("qsolog-lotw", ".adi")
        try {
            f.writeText(ru.r3xed.qsolog.data.OnlineLogs.file(list), Charsets.UTF_8)
            val p = ProcessBuilder(exe, "-d", "-u", "-a", "compliant", "-x", "-l", online.lotwLocation.trim(), f.absolutePath)
                .redirectErrorStream(true).start()
            val out = StringBuilder()
            val reader = kotlin.concurrent.thread(isDaemon = true) { p.inputStream.bufferedReader().forEachLine { out.appendLine(it) } }
            if (!p.waitFor(10, java.util.concurrent.TimeUnit.MINUTES)) {
                p.destroyForcibly()
                return@withContext ru.r3xed.qsolog.data.UploadResult(emptyList(), 0, tr("TQSL не закончил работу за 10 минут"))
            }
            reader.join(1000)
            when (val code = p.exitValue()) {
                0 -> ru.r3xed.qsolog.data.UploadResult(list, 0, null)
                8 -> ru.r3xed.qsolog.data.UploadResult(list, list.size, null)
                9 -> ru.r3xed.qsolog.data.UploadResult(list, 0, tr("часть связей LoTW уже получал раньше"))
                else -> ru.r3xed.qsolog.data.UploadResult(emptyList(), 0, tr("TQSL завершился с кодом %s: %s", code, out.lines().lastOrNull { it.isNotBlank() }.orEmpty().take(160)))
            }
        } catch (e: Exception) {
            ru.r3xed.qsolog.data.UploadResult(emptyList(), 0, tr("Не удалось запустить TQSL: %s", e.message ?: e.javaClass.simpleName))
        } finally {
            f.delete()
        }
    }

    // ---------- additional settings: keys, programs started with QSO-LOG ----------

    var keymap by mutableStateOf(KeyMap.custom); private set

    fun changeKeymap(m: Map<KeyAction, List<Chord>>) {
        KeyMap.custom = m
        keymap = m
        prefs.keymap = KeyMap.encode(m)
    }

    var startApps by mutableStateOf(StartApps.decode(prefs.startApps)); private set

    fun changeStartApps(list: List<StartApp>) {
        startApps = list
        prefs.startApps = StartApps.encode(list)
    }

    /** The programs this run of QSO-LOG started, to close the ones marked "закрывать вместе с QSO-LOG". */
    private val started = mutableListOf<Pair<StartApp, Process>>()

    /** Starts the enabled programs that are not running yet; says which could not start. */
    fun launchStartApps() {
        val failed = mutableListOf<String>()
        startApps.filter { it.enabled }.forEach { a ->
            if (started.any { it.first.target == a.target && it.second.isAlive } || StartLauncher.running(a)) return@forEach
            try {
                started += a to StartLauncher.start(a)
            } catch (e: Exception) {
                failed += a.title + ": " + (e.message ?: e.javaClass.simpleName)
            }
        }
        if (failed.isNotEmpty()) say(tr("Не удалось запустить: %s", failed.joinToString("; ")))
    }

    /** On exit: the programs marked so are closed. */
    fun stopStartApps() {
        started.filter { it.first.closeOnExit }.forEach { (_, p) -> runCatching { p.destroy() } }
        started.clear()
    }

    private fun catFollowNewCard() {
        val f = form
        catWrote = CatWrote(f.freq, f.band, f.mode, f.rstSent)
        rig?.let(::applyRig)
    }

    /** The mode CAT last told and when it was last seen to change: see [CatModes.forCard]. */
    private var catModeSeen: String? = null
    private var catModeAt = 0L

    private fun noteCatMode(s: RigState) {
        val m = s.radioMode ?: return
        if (catModeSeen != null && m != catModeSeen) catModeAt = System.currentTimeMillis()
        catModeSeen = m
    }

    /** The radio's mode for the card: its own, or the digital mode of the program working on it ([CatModes.forCard]). */
    private fun radioModeFor(s: RigState): String? {
        if (s !== catRig) return s.radioMode
        val d = digiRig?.takeIf { it.radioMode?.uppercase() in MODES }
        val heard = maxOf(d?.at ?: 0, (digiStatus as? DigiStatus.Listening)?.heardAt ?: 0)
        return CatModes.forCard(s, d, System.currentTimeMillis() - heard < 45_000, catModeAt)
    }

    /** The open new card takes the radio's frequency, band, mode and S-meter — the fields not changed by hand. */
    private fun applyRig(s: RigState) {
        if (System.currentTimeMillis() < rigHoldUntil) return
        val w = catWrote ?: return
        if ((pane != Pane.Edit && pane != Pane.Contest) || !form.isNew) return
        val c = catConfig
        var f = form
        if (c.followFreq && f.freq == w.freq && f.band == w.band) s.freqMhz?.let { mhz ->
            f = f.copy(freq = mhz, band = bandForFreq(mhz.toDouble()) ?: f.band)
        }
        if (c.followMode && f.mode == w.mode) radioModeFor(s)?.let { CatModes.toLog(it, f.mode) }?.let { m ->
            if (m != f.mode) f = withMode(f, m)
        }
        if (c.sMeterToRst && f.rstSent == w.rst) s.sDb?.let { db -> f = f.copy(rstSent = CatFormat.rstWithS(f.rstSent, db)) }
        catWrote = CatWrote(f.freq, f.band, f.mode, f.rstSent)
        if (f == form) return
        val before = form
        form = f
        // The radio's values are not the user's changes: closing the card does not ask about them.
        formOriginal = formOriginal?.let { o ->
            if (o.freq == before.freq && o.band == before.band && o.mode == before.mode && o.rstSent == before.rstSent && o.rstRcvd == before.rstRcvd)
                o.copy(freq = f.freq, band = f.band, mode = f.mode, rstSent = f.rstSent, rstRcvd = f.rstRcvd) else o
        }
    }

    // ---------- WSJT-X, JTDX, MSHV ----------

    var digiConfig by mutableStateOf(prefs.digi); private set
    var digiStatus by mutableStateOf<DigiStatus>(DigiStatus.Off); private set
    private var digiListener: DigiListener? = null
    private var digiRestartJob: Job? = null
    private val digiLock = Mutex()

    fun changeDigi(c: DigiConfig) {
        val old = digiConfig
        if (c == old) return
        digiConfig = c
        prefs.digi = c
        if (c.copy(openCard = old.openCard) == old) return
        // Typing a port or a group: listen again once the typing pauses.
        digiRestartJob?.cancel()
        digiRestartJob = scope.launch {
            if (c.enabled == old.enabled) delay(700)
            restartDigi()
        }
    }

    fun restartDigi() {
        digiListener?.stop()
        digiListener = null
        digiStatus = DigiStatus.Off
        val c = digiConfig
        if (!c.enabled) return
        lateinit var l: DigiListener
        l = DigiListener(
            c,
            { st -> scope.launch { if (digiListener === l) digiStatus = st } },
            { qsos, from -> scope.launch { if (digiListener === l) logDigi(qsos, from) } },
            onDial = { m -> scope.launch { if (digiListener === l) onDigiDial(m) } },
            onDx = { m -> scope.launch { if (digiListener === l) onDigiDx(m) } },
        )
        digiListener = l
        l.start()
    }

    /** The app closes: the cluster connection goes too. */
    fun stopDxCluster() = stopDx()

    // ---------- fldigi (its XML-RPC) ----------

    var fldigiConfig by mutableStateOf(prefs.fldigi); private set
    var fldigiStatus by mutableStateOf<DigiStatus>(DigiStatus.Off); private set
    private var fldigiListener: ru.r3xed.qsolog.digi.FldigiListener? = null
    private var fldigiRestartJob: Job? = null

    fun changeFldigi(c: ru.r3xed.qsolog.digi.FldigiConfig) {
        val old = fldigiConfig
        if (c == old) return
        fldigiConfig = c
        prefs.fldigi = c
        fldigiRestartJob?.cancel()
        fldigiRestartJob = scope.launch {
            if (c.enabled == old.enabled) delay(700)
            restartFldigi()
        }
    }

    fun restartFldigi() {
        fldigiListener?.stop()
        fldigiListener = null
        fldigiStatus = DigiStatus.Off
        val c = fldigiConfig
        if (!c.enabled) return
        lateinit var l: ru.r3xed.qsolog.digi.FldigiListener
        l = ru.r3xed.qsolog.digi.FldigiListener(
            c,
            { st -> scope.launch { if (fldigiListener === l) fldigiStatus = st } },
            { qsos, from -> scope.launch { if (fldigiListener === l) logDigi(qsos, from) } },
            { call, mode -> scope.launch { if (fldigiListener === l) onDigiDx(ru.r3xed.qsolog.digi.Wsjtx.Message.Status("fldigi", 0, mode, call, false), c.openCard) } },
        )
        fldigiListener = l
        l.start()
    }

    fun stopDigi() {
        fldigiListener?.stop()
        fldigiListener = null
        digiListener?.stop()
        digiListener = null
    }

    /**
     * A contact logged in WSJT-X: straight into the log, with "Моя станция" from the settings where the program did
     * not say, then name and QTH from QRZ.ru. The same contact twice (WSJT-X sends it as fields and as ADIF) is one.
     */
    private suspend fun logDigi(qsos: List<Qso>, from: String) {
        val s = settings
        // The card opened for this station ([onDigiDx]) goes into the record: what the callbooks found, the user's note.
        if (digiCardOpen) stopCardRecording()
        val card = form.takeIf { f -> digiCardOpen && qsos.any { it.call.equals(f.call, ignoreCase = true) } }
        val added = digiLock.withLock {
            withContext(Dispatchers.IO) {
                qsos.mapNotNull { q0 ->
                    val mine = card != null && q0.call.equals(card.call, ignoreCase = true)
                    val q1 = if (mine) q0.withCard(card!!) else q0
                    val q = q1.copy(
                        myCall = q1.myCall.ifBlank { s.myCall.trim().uppercase() },
                        myLocator = q1.myLocator.ifBlank { s.myLocator.trim() },
                        power = q1.power.ifBlank { s.power.trim() },
                        adif = s.station + q1.adif,
                        pendingLookup = hasQrzAccount && !(mine && card!!.infoFromQrz),
                    ).withDistance(s.myPosition)
                    // Saved by hand from the card too ("+ следующая"): the log keeps one (GitHub #17).
                    if (db.exists(q) || db.existsNear(q, ru.r3xed.qsolog.digi.DIGI_SAME_QSO_MS)) null else q.copy(id = db.save(q))
                }
            }
        }
        // The next call to this station opens its card again, with the repeat ([onDigiDx]).
        qsos.lastOrNull()?.call?.uppercase()?.takeIf { it == digiDx }?.let { digiLoggedCall = it; digiLoggedQuiet = false }
        if (card != null && digiCardOpen && form.call == card.call) {
            // Saved with the contact: closing must not delete the voice note.
            form = form.copy(audio = "")
            digiCardSession = -1
            closeEditor()
        }
        if (added.isEmpty()) return
        reload(added.map { it.id })
        queueHamlog(added.filter { !ru.r3xed.qsolog.data.Swl.isSwl(it) }.map { it.id })
        // The log shows the new contact, as after saving a card (a new day's group would start above the view).
        newSavedId = added.maxByOrNull { it.timeUtc }?.id
        newSavedTick++
        say(if (added.size == 1) tr("Связь с %s из %s записана", added[0].call, from) else tr("Из %s записано связей: %s", from, added.size))
        if (hasQrzAccount) added.filter { it.pendingLookup }.forEach { q ->
            refreshing = refreshing + q.id
            try { fillFromQrz(q) } finally { refreshing = refreshing - q.id }
            reload(listOf(q.id))
        }
    }

    /** The kept place of a window (see WindowPlaces). */
    fun windowPlace(name: String): String = prefs.text("window_$name")

    fun keepWindowText(name: String, text: String) {
        if (text != prefs.text("window_$name")) prefs.putText("window_$name", text)
    }

    fun keepWindow(name: String, ws: androidx.compose.ui.window.WindowState) {
        val was = prefs.text("window_$name")
        val now = WindowPlaces.text(ws, was) ?: return
        if (now != was) prefs.putText("window_$name", now)
    }

    fun flushSettings() {
        saveSettingsJob?.cancel()
        prefs.save(settings)
    }

    /** Result of "Проверить вход" for the site account. */
    var qrzSiteStatus by mutableStateOf<String?>(null); private set
    var qrzSiteOk by mutableStateOf<Boolean?>(null); private set

    fun testQrzSite() {
        scope.launch {
            qrzSiteOk = null
            qrzSiteStatus = tr("Проверяю…")
            qrzSite.reset()
            try {
                qrzSite.login()
                qrzSiteOk = true
                qrzSiteStatus = tr("Вход выполнен")
            } catch (e: QrzException) {
                qrzSiteOk = false
                qrzSiteStatus = e.message
            } catch (e: Exception) {
                qrzSiteOk = false
                qrzSiteStatus = networkError(e).replace("api.qrz.ru", "www.qrz.ru")
            }
        }
    }

    fun testQrz() {
        scope.launch {
            qrzOk = null
            qrzStatus = tr("Проверяю…")
            qrz.reset()
            try {
                qrz.login()
                qrzOk = true
                qrzStatus = tr("Подключено")
            } catch (e: QrzException) {
                qrzOk = false
                qrzStatus = e.message
            } catch (e: Exception) {
                qrzOk = false
                qrzStatus = networkError(e)
            }
        }
    }

    /** Fills my locator from QRZ.ru, or from the QTH address via OpenStreetMap search. */
    fun findMyLocator() {
        scope.launch {
            val s = settings
            var pos: LatLon? = null
            var qth = s.myQth
            if (s.myCall.isNotBlank() && hasQrzAccount) {
                try {
                    qrzLookup(s.myCall)?.let { info ->
                        pos = info.position
                        if (qth.isBlank()) qth = info.city
                    }
                } catch (_: Exception) {
                }
            }
            if (pos == null && qth.isNotBlank()) pos = geocode(qth)
            val found = pos
            if (found == null) {
                say(tr("Не удалось найти координаты. Введите локатор вручную"))
            } else {
                val loc = Geo.latLonToLocator(found)
                updateSettings(settings.copy(myLocator = loc, myQth = qth))
                say(tr("Локатор определён: %s", loc))
            }
        }
    }

    /** OpenStreetMap Nominatim: https://nominatim.org/release-docs/latest/api/Search/ */
    private suspend fun geocode(address: String): LatLon? = withContext(Dispatchers.IO) {
        try {
            val url = URL("https://nominatim.openstreetmap.org/search?format=json&limit=1&accept-language=ru&q=" + URLEncoder.encode(address, "UTF-8"))
            val conn = url.openConnection() as HttpURLConnection
            conn.setRequestProperty("User-Agent", USER_AGENT)
            conn.connectTimeout = 10_000
            conn.readTimeout = 10_000
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val lat = Regex("\"lat\"\\s*:\\s*\"([-0-9.]+)\"").find(body)?.groupValues?.get(1)?.toDouble()
            val lon = Regex("\"lon\"\\s*:\\s*\"([-0-9.]+)\"").find(body)?.groupValues?.get(1)?.toDouble()
            if (lat != null && lon != null) LatLon(lat, lon) else null
        } catch (_: Exception) {
            null
        }
    }

    // ---------- CSV ----------

    /** An ADIF file read and waiting for its encoding (see AdifImportDialog): its name and bytes. */
    var adifImport by mutableStateOf<Pair<String, ByteArray>?>(null)

    /** Reads the file and shows the import dialog, where the encoding is chosen. */
    fun importAdif(file: File) {
        scope.launch {
            try {
                adifImport = file.name to withContext(Dispatchers.IO) { file.readBytes() }
            } catch (e: Exception) {
                say(tr("Не удалось прочитать файл: %s", e.message))
            }
        }
    }

    fun importAdif(bytes: ByteArray, charset: java.nio.charset.Charset) {
        adifImport = null
        scope.launch {
            val msg = try {
                val (added, dup, bad) = withContext(Dispatchers.IO) {
                    // One contact at a time, straight into the log: a large file does not fit a phone's memory as a list.
                    var read = 0
                    var bad = 0
                    val rows = Adif.records(bytes, charset).mapNotNull { r ->
                        val q = Adif.toQso(r)
                        if (q == null) { bad++; return@mapNotNull null }
                        read++
                        // A voice note name only means something if the file is on this computer.
                        val withAudio = if (q.audio.isNotBlank() && !voice.file(q.audio).exists()) q.copy(audio = "") else q
                        withAudio.withDistance(settings.myPosition)
                    }
                    val added = db.insertAll(rows)
                    Triple(added, read - added, bad)
                }
                buildString {
                    append(tr("Импортировано из ADIF: %s", added))
                    if (dup > 0) append(tr(", повторов пропущено: %s", dup))
                    if (bad > 0) append(tr(", записей с ошибками: %s", bad))
                }
            } catch (e: Exception) {
                tr("Не удалось прочитать файл: %s", e.message)
            }
            reload()
            say(msg)
        }
    }

    fun importCsv(file: File) {
        scope.launch {
            val msg = try {
                val (added, dup, bad) = withContext(Dispatchers.IO) {
                    val r = file.inputStream().use { Csv.import(it) }
                    val added = db.insertAll(r.rows.map { it.withDistance(settings.myPosition) })
                    Triple(added, r.rows.size - added, r.skipped)
                }
                buildString {
                    append(tr("Импортировано: %s", added))
                    if (dup > 0) append(tr(", повторов пропущено: %s", dup))
                    if (bad > 0) append(tr(", строк с ошибками: %s", bad))
                }
            } catch (e: Exception) {
                tr("Не удалось прочитать файл: %s", e.message)
            }
            reload()
            say(msg)
        }
    }
}

/** A pause between two callbook lookups of the contacts saved without an answer, not to hammer the callbooks. */
private const val FILL_PAUSE_MS = 400L

/** How often contacts saved without the callbook's answer are looked up again. */
private const val RETRY_LOOKUP_MS = 2 * 60_000L
