package ru.r3xed.qsolog.data

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey

class Settings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    // The QRZ.ru password lives in a separate, encrypted file. Opening it (Android Keystore, Tink) takes a noticeable
    // part of a second, so it is opened on first use — off the main thread at start (see [loadSecrets]).
    private val secret: SharedPreferences by lazy { openSecret(context) }

    private fun openSecret(context: Context): SharedPreferences = try {
        val key = MasterKey.Builder(context).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            context, "secret", key,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    } catch (e: Exception) {
        context.getSharedPreferences("secret_fallback", Context.MODE_PRIVATE)
    }

    // Typed reads that survive a value kept as text: before 3.2 the settings sync wrote a key it did not know as text
    // ("compact_log" from the computer, "log_pane_fraction" from another phone), and getBoolean on it closed the app at
    // every start (ClassCastException). Such a value is read from its text and kept in its type from then on.
    private fun bool(k: String, def: Boolean): Boolean = try { prefs.getBoolean(k, def) } catch (e: ClassCastException) {
        val v = prefs.all[k]?.toString()?.trim()
        val b = if (v.equals("true", true)) true else if (v.equals("false", true)) false else def
        prefs.edit().putBoolean(k, b).apply()
        b
    }

    private fun int(k: String, def: Int): Int = try { prefs.getInt(k, def) } catch (e: ClassCastException) {
        val n = prefs.all[k]?.toString()?.trim()?.let { it.toIntOrNull() ?: it.toDoubleOrNull()?.toInt() } ?: def
        prefs.edit().putInt(k, n).apply()
        n
    }

    private fun long(k: String, def: Long): Long = try { prefs.getLong(k, def) } catch (e: ClassCastException) {
        val n = prefs.all[k]?.toString()?.trim()?.toLongOrNull() ?: def
        prefs.edit().putLong(k, n).apply()
        n
    }

    private fun float(k: String, def: Float): Float = try { prefs.getFloat(k, def) } catch (e: ClassCastException) {
        val n = prefs.all[k]?.toString()?.trim()?.toFloatOrNull() ?: def
        prefs.edit().putFloat(k, n).apply()
        n
    }

    /** The settings without the passwords: quick, from the plain file. The passwords come from [loadSecrets]. */
    /** Plain text settings of 2.9.1 (filters, backups, activation, cluster alerts): one key each. */
    fun text(key: String, def: String = ""): String = prefs.getString(key, def) ?: def
    fun putText(key: String, value: String) = prefs.edit().putString(key, value).apply()
    /** Null — never set, unlike a blank one. */
    fun textOrNull(key: String): String? = prefs.getString(key, null)
    fun putTextOrNull(key: String, value: String?) = prefs.edit().apply { if (value == null) remove(key) else putString(key, value) }.apply()

    /** This phone's HAMLOG connection (see [Hamlog]): encrypted, written at once (the old refresh token is spent), never synced. */
    fun hamlogLink(): String = secret.getString("hamlog_link", "") ?: ""
    fun saveHamlogLink(l: Hamlog.Link?) { secret.edit().putString("hamlog_link", l?.encode().orEmpty()).commit() }

    fun loadPublic() = StationSettings(
        myCall = prefs.getString("my_call", "") ?: "",
        myLocator = prefs.getString("my_locator", "") ?: "",
        myQth = prefs.getString("my_qth", "") ?: "",
        qrzLogin = prefs.getString("qrz_login", "") ?: "",
        qrzSiteEmail = prefs.getString("qrz_site_email", "") ?: "",
        qrzComXmlLogin = prefs.getString("qrzcom_xml_login", "") ?: "",
        qrzComLogin = prefs.getString("qrzcom_login", "") ?: "",
        hamqthLogin = prefs.getString("hamqth_login", "") ?: "",
        qrzcqLogin = prefs.getString("qrzcq_login", "") ?: "",
        power = prefs.getString("my_power", "") ?: "",
        station = AdifLabels.MINE.keys.associateWith { prefs.getString("station_$it", "") ?: "" }.filterValues { it.isNotEmpty() },
    )

    /** [s] with the passwords from the encrypted file; slow the first time — call it off the main thread. */
    fun loadSecrets(s: StationSettings) = s.copy(
        qrzPassword = secret.getString("qrz_password", "") ?: "",
        qrzSitePassword = secret.getString("qrz_site_password", "") ?: "",
        qrzComXmlPassword = secret.getString("qrzcom_xml_password", "") ?: "",
        qrzComPassword = secret.getString("qrzcom_password", "") ?: "",
        hamqthPassword = secret.getString("hamqth_password", "") ?: "",
        qrzcqPassword = secret.getString("qrzcq_password", "") ?: "",
    )

    fun save(s: StationSettings) {
        prefs.edit()
            .putString("my_call", s.myCall.trim().uppercase())
            .putString("my_locator", s.myLocator.trim())
            .putString("my_qth", s.myQth.trim())
            .putString("qrz_login", s.qrzLogin.trim())
            .putString("qrz_site_email", s.qrzSiteEmail.trim())
            .putString("qrzcom_xml_login", s.qrzComXmlLogin.trim())
            .putString("qrzcom_login", s.qrzComLogin.trim())
            .putString("hamqth_login", s.hamqthLogin.trim())
            .putString("qrzcq_login", s.qrzcqLogin.trim())
            .putString("my_power", s.power.trim())
            .apply {
                for (key in AdifLabels.MINE.keys) putString("station_$key", s.station[key].orEmpty().trim())
            }
            .apply()
        secret.edit().putString("qrz_password", s.qrzPassword).putString("qrz_site_password", s.qrzSitePassword)
            .putString("qrzcom_password", s.qrzComPassword).putString("hamqth_password", s.hamqthPassword)
            .putString("qrzcq_password", s.qrzcqPassword).putString("qrzcom_xml_password", s.qrzComXmlPassword).apply()
    }

    /** The online logbooks' accounts: the e-mail and the TQSL location plain, the keys and the password encrypted. Slow — off the main thread. */
    fun loadOnline(): OnlineConfig = OnlineConfig.from(
        OnlineConfig.PUBLIC_KEYS.associateWith { prefs.getString(it, null) } + OnlineConfig.SECRET_KEYS.associateWith { secret.getString(it, null) },
    )

    fun saveOnline(c: OnlineConfig) {
        prefs.edit().apply { c.publicMap().forEach { (k, v) -> putString(k, v.trim()) }; OnlineConfig.OLD_KEYS.forEach(::remove) }.apply()
        secret.edit().apply { c.secretMap().forEach { (k, v) -> putString(k, v.trim()) }; OnlineConfig.OLD_KEYS.forEach(::remove) }.apply()
    }

    /** Band, mode and frequency from the previous contact, so the next one starts pre-filled. */
    var lastBand: String
        get() = prefs.getString("last_band", "20m") ?: "20m"
        set(v) = prefs.edit().putString("last_band", v).apply()
    var lastMode: String
        get() = prefs.getString("last_mode", "SSB") ?: "SSB"
        set(v) = prefs.edit().putString("last_mode", v).apply()
    var lastFreq: String
        get() = prefs.getString("last_freq", "") ?: ""
        set(v) = prefs.edit().putString("last_freq", v).apply()
    /** Bands and modes shown as buttons in the contact card. */
    var enabledBands: Set<String>
        get() = prefs.getStringSet("enabled_bands", null)?.toSet()?.takeIf { s -> s.any { it in BANDS } } ?: DEFAULT_BANDS.toSet()
        set(v) = prefs.edit().putStringSet("enabled_bands", v).apply()
    var enabledModes: Set<String>
        get() = prefs.getStringSet("enabled_modes", null)?.toSet()?.takeIf { s -> s.any { it in MODES } } ?: DEFAULT_MODES.toSet()
        set(v) = prefs.edit().putStringSet("enabled_modes", v).apply()

    /** Second lookup source: country and region by prefix from HamQTH (free, no account). On by default. */
    /** Interface language code: "system", "ru" or "en" (see ru.r3xed.qsolog.Lang). */
    var language: String
        // An update of a set-up app keeps Russian (it was the only language); a new install follows the system.
        get() = prefs.getString("language", null) ?: if (prefs.contains("my_call")) "ru" else "system"
        set(v) = prefs.edit().putString("language", v).apply()
    /** Time of a new contact: when the card was opened (false) or when it is saved (true). */
    var timeOnSave: Boolean
        get() = bool("time_on_save", false)
        set(v) = prefs.edit().putBoolean("time_on_save", v).apply()
    /** The screen stays on while the app is open. */
    var keepScreenOn: Boolean
        get() = bool("keep_screen_on", false)
        set(v) = prefs.edit().putBoolean("keep_screen_on", v).apply()
    /** How long a finger rests on the app's keypad before it moves the cursor, ms. */
    var keypadHoldMs: Int
        get() = int("keypad_hold_ms", 400)
        set(v) = prefs.edit().putInt("keypad_hold_ms", v).apply()
    var hamqthEnabled: Boolean
        get() = bool("hamqth_enabled", true)
        set(v) = prefs.edit().putBoolean("hamqth_enabled", v).apply()
    /** A station worked before fills the card from its latest contact in the log instead of the callbooks. */
    var infoFromLog: Boolean
        get() = bool("info_from_log", false)
        set(v) = prefs.edit().putBoolean("info_from_log", v).apply()
    /** "Только имя": the callbooks' name goes into the card without the patronymic and the surname. */
    /** "Латиница": the callbooks' answers in Latin letters. */
    var latinLookup: Boolean
        get() = bool("lookup_latin", false)
        set(v) = prefs.edit().putBoolean("lookup_latin", v).apply()

    var nameOnly: Boolean
        get() = bool("name_only", false)
        set(v) = prefs.edit().putBoolean("name_only", v).apply()
    /** "Масштаб интерфейса" in percent: 100, 70 or 50 (UiScale.PHONE). */
    var uiScale: Int
        get() = int("ui_scale", 100)
        set(v) = prefs.edit().putInt("ui_scale", v).apply()
    /** Last ЕРМАК / Cabrillo export: format name, CONTEST code, CATEGORY-OPERATOR. */
    /** ADIF export encoding: UTF-8 (most programs and sites) or Windows-1251 (LogHX, UR5EQF). */
    /** Stations looked up but not logged are kept in the search history (off until switched on). */
    var searchHistory: Boolean
        get() = bool("search_history", false)
        set(v) = prefs.edit().putBoolean("search_history", v).apply()
    var adifUtf8: Boolean
        get() = bool("adif_utf8", true)
        set(v) = prefs.edit().putBoolean("adif_utf8", v).apply()
    var contestFormat: String
        get() = prefs.getString("contest_format", "ERMAK") ?: "ERMAK"
        set(v) = prefs.edit().putString("contest_format", v).apply()
    var contestCode: String
        get() = prefs.getString("contest_code", "") ?: ""
        set(v) = prefs.edit().putString("contest_code", v).apply()
    /** The other lines of the contest report's header ([ru.r3xed.qsolog.data.Cabrillo.Header.extras]). */
    var contestExtras: String
        get() = prefs.getString("contest_extras", "") ?: ""
        set(v) = prefs.edit().putString("contest_extras", v).apply()
    var contestOperator: String
        get() = prefs.getString("contest_operator", "SINGLE-OP") ?: "SINGLE-OP"
        set(v) = prefs.edit().putString("contest_operator", v).apply()
    /** Colour theme: "system" (follow Android), "light" or "dark". */
    var theme: String
        get() = prefs.getString("theme", "system") ?: "system"
        set(v) = prefs.edit().putString("theme", v).apply()
    /** The colours of the user's own theme ([ru.r3xed.qsolog.data.CustomTheme.encode]). */
    var customTheme: String
        get() = prefs.getString("custom_theme", "") ?: ""
        set(v) = prefs.edit().putString("custom_theme", v).apply()
    /** The contrast outline of the input field with the cursor. */
    var focusRing: Boolean
        get() = bool("focus_ring", false)
        set(v) = prefs.edit().putBoolean("focus_ring", v).apply()
    /** "Максимальный контраст" of the interface. */
    var highContrast: Boolean
        get() = bool("high_contrast", false)
        set(v) = prefs.edit().putBoolean("high_contrast", v).apply()
    /** App starts so far; the "hold to record" hint under the add button shows only on the first few. */
    /** The first-start setup has been shown (finished or put off). */
    var welcomeDone: Boolean
        get() = bool("welcome_done", false)
        set(v) = prefs.edit().putBoolean("welcome_done", v).apply()
    /** The version whose "Что нового" has been shown; empty — none yet. */
    var whatsNewSeen: String
        get() = prefs.getString("whats_new_seen", "") ?: ""
        set(v) = prefs.edit().putString("whats_new_seen", v).apply()
    /** A newer version is looked for at every start (on since 2.7). */
    var autoUpdateCheck: Boolean
        get() = bool("auto_update_check", true)
        set(v) = prefs.edit().putBoolean("auto_update_check", v).apply()
    /** The version whose "Доступна версия" window was closed: it is not offered again at start. */
    var updateDismissed: String
        get() = prefs.getString("update_dismissed", "") ?: ""
        set(v) = prefs.edit().putString("update_dismissed", v).apply()
    var launchCount: Int
        get() = int("launch_count", 0)
        set(v) = prefs.edit().putInt("launch_count", v).apply()
    /** Contest mode: the number the next contest contact sends (its STX_STRING). */
    var contestSerial: Int
        get() = int("contest_serial", 1)
        set(v) = prefs.edit().putInt("contest_serial", v).apply()

    /** Contest mode: send the same code with every contact (a region, a zone: "MO69", "16") instead of a serial. */
    var contestSentFixed: Boolean
        get() = bool("contest_sent_fixed", false)
        set(v) = prefs.edit().putBoolean("contest_sent_fixed", v).apply()
    var contestSentText: String
        get() = prefs.getString("contest_sent_text", "") ?: ""
        set(v) = prefs.edit().putString("contest_sent_text", v).apply()

    /** Table sync: the address of the Apps Script web app (…/exec) and what the device remembers between syncs. */
    var sheetUrl: String
        get() = prefs.getString("sheet_url", "") ?: ""
        set(v) = prefs.edit().putString("sheet_url", v).apply()
    var sheetSince: String
        get() = prefs.getString("sheet_since", "") ?: ""
        set(v) = prefs.edit().putString("sheet_since", v).apply()
    var sheetLastPush: Long
        get() = long("sheet_last_push", 0)
        set(v) = prefs.edit().putLong("sheet_last_push", v).apply()
    var sheetStatus: String
        get() = prefs.getString("sheet_status", "") ?: ""
        set(v) = prefs.edit().putString("sheet_status", v).apply()

    /**
     * The app's own keyboard in the QSO cards (normal and contest) instead of the system one, and its size.
     * Before 0.34.0 it was a contest-only switch, `contest_keypad`: its value carries over.
     */
    var keypad: KeypadMode
        get() = prefs.getString("keypad", null)?.let { v -> KeypadMode.entries.firstOrNull { it.name == v } }
            ?: if (bool("contest_keypad", true)) KeypadMode.NORMAL else KeypadMode.OFF
        set(v) = prefs.edit().putString("keypad", v.name).apply()

    /** Contest mode: the QTH locators are exchanged too (VHF contests): two more fields in the card. */
    var contestGrids: Boolean
        get() = bool("contest_grids", false)
        set(v) = prefs.edit().putBoolean("contest_grids", v).apply()
    /** The locator the contest card sends, when it differs from the station's (a portable QTH); empty — the station's. */
    var contestMyLocator: String
        get() = prefs.getString("contest_my_locator", "") ?: ""
        set(v) = prefs.edit().putString("contest_my_locator", v).apply()

    /** Contest card: the RST fields are shown (else folded into one line). */
    var contestRstShown: Boolean
        get() = bool("contest_rst_shown", true)
        set(v) = prefs.edit().putBoolean("contest_rst_shown", v).apply()
    /** «Простой интерфейс»: the ⋮ menu shows the everyday items; this device only. */
    var simpleUi: Boolean
        get() = bool("ui_simple", false)
        set(v) = prefs.edit().putBoolean("ui_simple", v).apply()
    /** «Плотный журнал»: one line a contact in the log. */
    var compactLog: Boolean
        get() = bool("compact_log", false)
        set(v) = prefs.edit().putBoolean("compact_log", v).apply()
    /** Contest card: the participants list is open. */
    var contestParticipants: Boolean
        get() = bool("contest_participants", false)
        set(v) = prefs.edit().putBoolean("contest_participants", v).apply()
    /** Wide screen (tablet across): the log's share of the width beside the card, 0.25–0.7. */
    var logPaneFraction: Float
        get() = float("log_pane_fraction", 0.42f).coerceIn(0.25f, 0.7f)
        set(v) = prefs.edit().putFloat("log_pane_fraction", v.coerceIn(0.25f, 0.7f)).apply()
    /** CAT: the transceiver's frequency, mode and S-meter (see ru.r3xed.qsolog.cat). */
    var cat: ru.r3xed.qsolog.cat.CatConfig
        get() = ru.r3xed.qsolog.cat.CatConfig.fromMap(
            ru.r3xed.qsolog.cat.CatConfig.KEYS.associateWith { prefs.getString(it, null) } +
                (ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD to secret.getString(ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD, "")),
            ru.r3xed.qsolog.cat.CatLinkType.USB,
        )
        set(v) {
            // The radio's network password is kept encrypted, with the other passwords.
            val m = v.toMap()
            prefs.edit().apply { (m - ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD).forEach { (k, x) -> putString(k, x) } }.apply()
            val pw = m[ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD].orEmpty()
            if (secret.getString(ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD, "") != pw) secret.edit().putString(ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD, pw).apply()
        }
    /** Contacts from WSJT-X, JTDX, MSHV over UDP (see ru.r3xed.qsolog.digi). */
    var digi: ru.r3xed.qsolog.digi.DigiConfig
        get() = ru.r3xed.qsolog.digi.DigiConfig.fromMap(ru.r3xed.qsolog.digi.DigiConfig.KEYS.associateWith { prefs.getString(it, null) })
        set(v) = prefs.edit().apply { v.toMap().forEach { (k, x) -> putString(k, x) } }.apply()
    /** "Мои станции" (see ru.r3xed.qsolog.data.MyStations.encode) and the one in work. */
    /** "Мои трансиверы" (see ru.r3xed.qsolog.cat.RigProfiles); their network passwords are kept encrypted. */
    var rigProfiles: ru.r3xed.qsolog.cat.RigProfiles.State
        get() = ru.r3xed.qsolog.cat.RigProfiles.State(
            (prefs.getString("rig_profiles", "") ?: "").let { t -> if (t.isEmpty()) emptyList() else ru.r3xed.qsolog.cat.RigProfiles.decode(t, secret.getString("rig_profile_passwords", "") ?: "") },
            prefs.getString("rig_profile", "") ?: "",
        )
        set(v) {
            prefs.edit().putString("rig_profiles", ru.r3xed.qsolog.cat.RigProfiles.encode(v.list)).putString("rig_profile", v.active).apply()
            secret.edit().putString("rig_profile_passwords", ru.r3xed.qsolog.cat.RigProfiles.passwords(v.list)).apply()
        }

    var stations: String
        get() = prefs.getString("my_stations", "") ?: ""
        set(v) = prefs.edit().putString("my_stations", v).apply()
    var activeStation: String
        get() = prefs.getString("my_station_active", "") ?: ""
        set(v) = prefs.edit().putString("my_station_active", v).apply()

    /** The DX cluster: node, login, tuning the radio from a spot (see ru.r3xed.qsolog.data.DxClusterConfig). */
    var dxCluster: ru.r3xed.qsolog.data.DxClusterConfig
        get() = ru.r3xed.qsolog.data.DxClusterConfig.fromMap(ru.r3xed.qsolog.data.DxClusterConfig.KEYS.associateWith { prefs.getString(it, null) })
        set(v) = prefs.edit().apply { v.toMap().forEach { (k, x) -> putString(k, x) } }.apply()
    var lastPower: String
        get() = prefs.getString("last_power", "") ?: ""
        set(v) = prefs.edit().putString("last_power", v).apply()

    /** Keys the user gave the actions (see ru.r3xed.qsolog.keys.KeyMap.encode). */
    var keymap: String
        get() = prefs.getString("keymap", "") ?: ""
        set(v) = prefs.edit().putString("keymap", v).apply()
    /** Telegraph on the DTR or RTS line of a USB adapter (see ru.r3xed.qsolog.cw). */
    var cw: ru.r3xed.qsolog.cw.CwConfig
        get() = ru.r3xed.qsolog.cw.CwConfig.fromMap(ru.r3xed.qsolog.cw.CwConfig.KEYS.associateWith { prefs.getString(it, null) })
        set(v) = prefs.edit().apply { v.toMap().forEach { (k, x) -> putString(k, x) } }.apply()
    /** Apps started together with QSO-LOG (see ru.r3xed.qsolog.data.StartApps.encode). */
    var startApps: String
        get() = prefs.getString("start_apps", "") ?: ""
        set(v) = prefs.edit().putString("start_apps", v).apply()
    /** After starting them, QSO-LOG comes back to the front at once; off: the last started app stays in front. */
    var startAppsReturn: Boolean
        get() = bool("start_apps_return", true)
        set(v) = prefs.edit().putBoolean("start_apps_return", v).apply()
    // ---------- the settings through a Google Table of their own (see ru.r3xed.qsolog.data.SettingsSync) ----------

    var settingsSyncOn: Boolean
        get() = bool("settings_sync_on", false)
        set(v) = prefs.edit().putBoolean("settings_sync_on", v).apply()
    /** The accounts of outside services go to the table too (they are then kept in the cloud). */
    var settingsSyncCreds: Boolean
        get() = bool("settings_sync_creds", false)
        set(v) = prefs.edit().putBoolean("settings_sync_creds", v).apply()
    var settingsSyncUrl: String
        get() = prefs.getString("settings_sync_url", "") ?: ""
        set(v) = prefs.edit().putString("settings_sync_url", v).apply()
    var settingsSyncStamp: String
        get() = prefs.getString("settings_sync_stamp", "") ?: ""
        set(v) = prefs.edit().putString("settings_sync_stamp", v).apply()
    var settingsSyncHash: String
        get() = prefs.getString("settings_sync_hash", "") ?: ""
        set(v) = prefs.edit().putString("settings_sync_hash", v).apply()
    var settingsSyncStatus: String
        get() = prefs.getString("settings_sync_status", "") ?: ""
        set(v) = prefs.edit().putString("settings_sync_status", v).apply()
    /** This device's name in the table: which one wrote the settings last. */
    val settingsSyncDevice: String
        get() = prefs.getString("settings_sync_device", null) ?: ("android-" + java.util.UUID.randomUUID().toString().take(8)).also {
            prefs.edit().putString("settings_sync_device", it).apply()
        }

    /** Every setting as text, the passwords and keys too (the sync then leaves out what it must). Slow — off the main thread. */
    fun syncSnapshot(): Map<String, String> {
        val plain = prefs.all.mapNotNull { (k, v) ->
            when (v) {
                null -> null
                is Set<*> -> k to v.map { it.toString() }.sorted().joinToString(",")
                else -> k to v.toString()
            }
        }.toMap()
        val secrets = SettingsSync.SECRET_KEYS.associateWith { secret.getString(it, "") ?: "" }.filterValues { it.isNotEmpty() }
        return plain + secrets
    }

    /** Writes the table's settings here, each in the type the app reads it in. Slow — off the main thread. */
    fun applySync(m: Map<String, String>) {
        val e = prefs.edit()
        val s = secret.edit()
        val existing = prefs.all
        m.forEach { (k, v) ->
            when {
                k in SettingsSync.SECRET_KEYS -> s.putString(k, v)
                k in BOOL_KEYS || existing[k] is Boolean -> e.putBoolean(k, v.toBoolean())
                k in INT_KEYS || existing[k] is Int -> v.toIntOrNull()?.let { e.putInt(k, it) }
                existing[k] is Long -> v.toLongOrNull()?.let { e.putLong(k, it) }
                k in FLOAT_KEYS || existing[k] is Float -> v.toFloatOrNull()?.let { e.putFloat(k, it) }
                k in SET_KEYS || existing[k] is Set<*> -> e.putStringSet(k, v.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet())
                else -> e.putString(k, v)
            }
        }
        e.commit()
        s.commit()
    }

    private companion object {
        val BOOL_KEYS = setOf(
            "adif_utf8", "auto_update_check", "contest_grids", "contest_keypad", "contest_rst_shown", "contest_sent_fixed",
            "focus_ring", "hamqth_enabled", "info_from_log", "keep_screen_on", "name_only", "search_history", "time_on_save",
            "compact_log", "contest_participants", "lookup_latin", "ui_simple",
        )
        val INT_KEYS = setOf("cat_tune_step", "keypad_hold_ms")
        val FLOAT_KEYS = setOf("log_pane_fraction")
        val SET_KEYS = setOf("enabled_bands", "enabled_modes")
    }

    /** The radio's last frequency on each band, "20m=14025000,40m=7074000": a band picked on the panel goes back there. */
    var bandMemory: String
        get() = prefs.getString("cat_band_memory", "") ?: ""
        set(v) = prefs.edit().putString("cat_band_memory", v).apply()
    /** The tuning step of the transceiver panel, Hz. */
    var tuneStep: Int
        get() = int("cat_tune_step", 100)
        set(v) = prefs.edit().putInt("cat_tune_step", v).apply()
}

/** The app's keyboard in the QSO cards: off (the system one), full size or compact (keys 30% lower). */
enum class KeypadMode { OFF, NORMAL, COMPACT }
