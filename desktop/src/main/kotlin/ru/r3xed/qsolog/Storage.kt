package ru.r3xed.qsolog

import com.github.javakeyring.Keyring
import ru.r3xed.qsolog.data.Adif
import ru.r3xed.qsolog.data.AdifLabels
import ru.r3xed.qsolog.data.CallHistory
import ru.r3xed.qsolog.data.Callsign
import ru.r3xed.qsolog.data.BANDS
import ru.r3xed.qsolog.data.DEFAULT_BANDS
import ru.r3xed.qsolog.data.MODES
import ru.r3xed.qsolog.data.DEFAULT_MODES
import ru.r3xed.qsolog.data.Qso
import ru.r3xed.qsolog.data.StationSettings
import ru.r3xed.qsolog.data.SyncStore
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.PreparedStatement
import java.sql.ResultSet
import java.sql.Types
import java.util.UUID
import java.util.Properties

/**
 * Per-user data folder: ~/Library/Application Support/QSO Log on macOS, %APPDATA%\QSO Log on Windows,
 * ~/.local/share/qso-log on Linux. The macOS and Windows folders keep the name from before the rename to QSO-LOG,
 * so existing logs and settings stay where they are. The `qsolog.data` system property overrides it (tests, screenshots).
 */
object AppDirs {
    val data: File by lazy {
        val os = System.getProperty("os.name").lowercase()
        val home = System.getProperty("user.home")
        val dir = System.getProperty("qsolog.data")?.let(::File) ?: when {
            os.contains("mac") -> File(home, "Library/Application Support/QSO Log")
            os.contains("win") -> File(System.getenv("APPDATA") ?: home, "QSO Log")
            else -> File(System.getenv("XDG_DATA_HOME")?.ifBlank { null } ?: "$home/.local/share", "qso-log")
        }
        dir.mkdirs()
        dir
    }
    val tiles: File get() = File(data, "tiles").apply { mkdirs() }
    val audio: File get() = File(data, "audio").apply { mkdirs() }
}

/** The log in a local SQLite file, same schema as the Android app. */
class QsoDb(file: File = File(AppDirs.data, "qsolog.db")) : SyncStore {
    private val conn: Connection = DriverManager.getConnection("jdbc:sqlite:${file.absolutePath}")

    init {
        conn.createStatement().use {
            it.executeUpdate(
                """
                CREATE TABLE IF NOT EXISTS qso (
                    id INTEGER PRIMARY KEY AUTOINCREMENT,
                    call TEXT NOT NULL,
                    time_utc INTEGER NOT NULL,
                    band TEXT, mode TEXT, freq TEXT,
                    rst_sent TEXT, rst_rcvd TEXT,
                    name TEXT, qth TEXT, country TEXT, locator TEXT,
                    lat REAL, lon REAL, distance_km REAL, bearing REAL,
                    power TEXT, qsl_sent INTEGER, qsl_rcvd INTEGER, comment TEXT,
                    my_call TEXT, my_locator TEXT,
                    created_at INTEGER, updated_at INTEGER
                )
                """.trimIndent()
            )
            // Columns added later, same names as on Android: extra ADIF fields in "<KEY:len>value" form (1.1.0),
            // voice note file and "QRZ.ru data still missing" mark (1.2.0).
            val have = it.executeQuery("PRAGMA table_info(qso)").use { rs -> buildSet { while (rs.next()) add(rs.getString("name")) } }
            if ("adif_extra" !in have) it.executeUpdate("ALTER TABLE qso ADD COLUMN adif_extra TEXT")
            if ("audio" !in have) it.executeUpdate("ALTER TABLE qso ADD COLUMN audio TEXT")
            if ("pending_lookup" !in have) it.executeUpdate("ALTER TABLE qso ADD COLUMN pending_lookup INTEGER")
            // The contact's identity across devices (1.12.0): a log from an older version gets UUIDs here, once.
            if ("uid" !in have) it.executeUpdate("ALTER TABLE qso ADD COLUMN uid TEXT")
            val missing = it.executeQuery("SELECT id FROM qso WHERE uid IS NULL OR uid = ''").use { rs -> buildList { while (rs.next()) add(rs.getLong(1)) } }
            if (missing.isNotEmpty()) {
                conn.autoCommit = false
                conn.prepareStatement("UPDATE qso SET uid = ? WHERE id = ?").use { st ->
                    for (id in missing) {
                        st.setString(1, UUID.randomUUID().toString())
                        st.setLong(2, id)
                        st.executeUpdate()
                    }
                }
                conn.commit()
                conn.autoCommit = true
            }
            it.executeUpdate("CREATE UNIQUE INDEX IF NOT EXISTS qso_uid ON qso(uid)")
            // Contacts deleted on this computer, so the table sync can delete them on the other devices.
            it.executeUpdate("CREATE TABLE IF NOT EXISTS qso_deleted (uid TEXT PRIMARY KEY, at INTEGER)")
            it.executeUpdate("CREATE INDEX IF NOT EXISTS qso_call ON qso(call)")
            it.executeUpdate("CREATE INDEX IF NOT EXISTS qso_time ON qso(time_utc)")
        }
    }

    @Synchronized
    fun all(query: String = ""): List<Qso> {
        // One copy of each repeated text for the whole log (see StringPool): a large log fits the memory.
        val pool = ru.r3xed.qsolog.data.StringPool()
        val list = conn.prepareStatement("SELECT * FROM qso ORDER BY time_utc DESC, id DESC").use { st ->
            st.fetchSize = 1000
            st.executeQuery().use { rs -> ArrayList<Qso>(1024).apply { while (rs.next()) add(ru.r3xed.qsolog.data.compactQso(rs.toQso(), pool)) }.also { it.trimToSize() } }
        }
        return search(list, query)
    }


    @Synchronized
    fun count(): Int = conn.createStatement().use { st -> st.executeQuery("SELECT COUNT(*) FROM qso").use { it.next(); it.getInt(1) } }

    @Synchronized
    fun history(call: String, excludeId: Long = 0): CallHistory =
        // R0DEMO/P and DL/R0DEMO are the same station as R0DEMO.
        conn.prepareStatement("SELECT * FROM qso WHERE ${Callsign.sqlMatch("call")} AND id != ? ORDER BY time_utc DESC").use { st ->
            Callsign.likeArgs(call).forEachIndexed { i, v -> st.setString(i + 1, v) }
            st.setLong(5, excludeId)
            st.executeQuery().use { rs -> CallHistory.of(buildList { while (rs.next()) add(rs.toQso()) }) }
        }

    @Synchronized
    fun get(id: Long): Qso? = conn.prepareStatement("SELECT * FROM qso WHERE id = ?").use { st ->
        st.setLong(1, id)
        st.executeQuery().use { if (it.next()) it.toQso() else null }
    }

    @Synchronized
    fun save(qso: Qso): Long {
        if (qso.id == 0L) return insertRow(qso)
        // A card saved from the editor may come without its UUID: the one in the database stays.
        conn.prepareStatement("UPDATE qso SET ${COLUMNS.joinToString { "$it = ?" }}, uid = COALESCE(NULLIF(?, ''), uid) WHERE id = ?").use { st ->
            st.bind(qso)
            st.setString(COLUMNS.size + 1, qso.uid)
            st.setLong(COLUMNS.size + 2, qso.id)
            st.executeUpdate()
        }
        return qso.id
    }

    /** Deletes the record and remembers its UUID: the next table sync deletes it on the other devices too. */
    @Synchronized
    fun delete(id: Long) {
        val uid = get(id)?.uid.orEmpty()
        if (uid.isNotBlank()) conn.prepareStatement("INSERT OR REPLACE INTO qso_deleted (uid, at) VALUES (?, ?)").use {
            it.setString(1, uid)
            it.setLong(2, System.currentTimeMillis())
            it.executeUpdate()
        }
        conn.prepareStatement("DELETE FROM qso WHERE id = ?").use { it.setLong(1, id); it.executeUpdate() }
    }

    /**
     * Deletes many records in one transaction (43 000 one by one took minutes, and a reload meanwhile brought part of
     * them back); each UUID is remembered for the table sync, as in [delete].
     */
    @Synchronized
    fun deleteMany(ids: Collection<Long>): Int {
        if (ids.isEmpty()) return 0
        val now = System.currentTimeMillis()
        conn.autoCommit = false
        try {
            var n = 0
            conn.prepareStatement("SELECT uid FROM qso WHERE id = ?").use { get ->
                conn.prepareStatement("INSERT OR REPLACE INTO qso_deleted (uid, at) VALUES (?, ?)").use { mark ->
                    conn.prepareStatement("DELETE FROM qso WHERE id = ?").use { del ->
                        for (id in ids) {
                            get.setLong(1, id)
                            val uid = get.executeQuery().use { if (it.next()) it.getString(1).orEmpty() else null } ?: continue
                            if (uid.isNotBlank()) { mark.setString(1, uid); mark.setLong(2, now); mark.executeUpdate() }
                            del.setLong(1, id)
                            n += del.executeUpdate()
                        }
                    }
                }
            }
            conn.commit()
            return n
        } catch (e: Exception) {
            conn.rollback()
            throw e
        } finally {
            conn.autoCommit = true
        }
    }

    /** Undo of [deleteMany]: the records come back in one transaction with a fresh change time (it wins over the deletion in the table). */
    @Synchronized
    fun restoreMany(list: List<Qso>) {
        val now = System.currentTimeMillis()
        conn.autoCommit = false
        try {
            for (q in list) insertRow(q.copy(id = 0, updatedAt = now))
            conn.commit()
        } catch (e: Exception) {
            conn.rollback()
            throw e
        } finally {
            conn.autoCommit = true
        }
    }

    // ---------- table sync ----------

    @Synchronized
    override fun changedSince(t: Long): List<Qso> = conn.prepareStatement("SELECT * FROM qso WHERE updated_at > ?").use { st ->
        st.setLong(1, t)
        st.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.toQso()) } }
    }

    @Synchronized
    override fun deletedSince(t: Long): List<Pair<String, Long>> = conn.prepareStatement("SELECT uid, at FROM qso_deleted WHERE at > ?").use { st ->
        st.setLong(1, t)
        st.executeQuery().use { rs -> buildList { while (rs.next()) add(rs.getString(1) to rs.getLong(2)) } }
    }

    @Synchronized
    override fun byUid(uid: String): Qso? = conn.prepareStatement("SELECT * FROM qso WHERE uid = ?").use { st ->
        st.setString(1, uid)
        st.executeQuery().use { if (it.next()) it.toQso() else null }
    }

    @Synchronized
    override fun insert(q: Qso) {
        save(q.copy(id = 0))
    }

    @Synchronized
    override fun update(q: Qso) {
        save(q)
    }

    @Synchronized
    override fun deleteByUid(uid: String) {
        conn.prepareStatement("DELETE FROM qso WHERE uid = ?").use { it.setString(1, uid); it.executeUpdate() }
    }

    @Synchronized
    override fun batch(block: () -> Unit) {
        conn.autoCommit = false
        try {
            block()
            conn.commit()
        } catch (e: Exception) {
            conn.rollback()
            throw e
        } finally {
            conn.autoCommit = true
        }
    }

    @Synchronized
    override fun markDeleted(uid: String, at: Long) {
        conn.prepareStatement("INSERT OR REPLACE INTO qso_deleted (uid, at) VALUES (?, ?)").use {
            it.setString(1, uid)
            it.setLong(2, at)
            it.executeUpdate()
        }
    }

    @Synchronized
    override fun changeUid(old: String, new: String) {
        conn.prepareStatement("UPDATE qso SET uid = ? WHERE uid = ?").use { it.setString(1, new); it.setString(2, old); it.executeUpdate() }
    }

    /** Deletes every record; returns how many there were. */
    @Synchronized
    fun deleteAll(): Int = conn.createStatement().use { it.executeUpdate("DELETE FROM qso") }

    /** Voice note files that records refer to. */
    @Synchronized
    fun audioFiles(): Set<String> = conn.createStatement().use { st ->
        st.executeQuery("SELECT audio FROM qso WHERE audio IS NOT NULL AND audio != ''").use { rs ->
            buildSet { while (rs.next()) add(rs.getString(1)) }
        }
    }

    /** The same UUID, or (for files without one) the same call, minute, band and mode: the same contact on import. */
    @Synchronized
    fun exists(qso: Qso): Boolean {
        if (qso.uid.isNotBlank() && conn.prepareStatement("SELECT 1 FROM qso WHERE uid = ? LIMIT 1").use { st ->
                st.setString(1, qso.uid)
                st.executeQuery().use { it.next() }
            }
        ) return true
        return conn.prepareStatement("SELECT 1 FROM qso WHERE call = ? AND time_utc / 60000 = ? AND band = ? AND mode = ? LIMIT 1").use { st ->
            st.setString(1, qso.call)
            st.setLong(2, qso.timeUtc / 60_000)
            st.setString(3, qso.band)
            st.setString(4, qso.mode)
            st.executeQuery().use { it.next() }
        }
    }

    /** The same station (as stored), band and mode within [ms] of [qso]'s time: a contact from WSJT-X already in the log. */
    @Synchronized
    fun existsNear(qso: Qso, ms: Long): Boolean =
        conn.prepareStatement("SELECT 1 FROM qso WHERE call = ? AND band = ? AND mode = ? AND ABS(time_utc - ?) <= ? LIMIT 1").use { st ->
            st.setString(1, qso.call)
            st.setString(2, qso.band)
            st.setString(3, qso.mode)
            st.setLong(4, qso.timeUtc)
            st.setLong(5, ms)
            st.executeQuery().use { it.next() }
        }

    @Synchronized
    fun insertAll(list: List<Qso>): Int = insertAll(list.asSequence())

    /** Adds the contacts not yet in the log, taking them one by one; all or none. */
    @Synchronized
    fun insertAll(list: Sequence<Qso>): Int {
        conn.autoCommit = false
        try {
            var added = 0
            for (q in list) if (!exists(q)) { insertRow(q.copy(id = 0)); added++ }
            conn.commit()
            return added
        } catch (e: Exception) {
            conn.rollback()
            throw e
        } finally {
            conn.autoCommit = true
        }
    }

    private fun insertRow(qso: Qso): Long {
        // Back again (undo, or from the table): no longer deleted.
        if (qso.uid.isNotBlank()) conn.prepareStatement("DELETE FROM qso_deleted WHERE uid = ?").use { it.setString(1, qso.uid); it.executeUpdate() }
        val sql = "INSERT INTO qso (${COLUMNS.joinToString()}, uid) VALUES (${COLUMNS.joinToString { "?" }}, ?)"
        conn.prepareStatement(sql, java.sql.Statement.RETURN_GENERATED_KEYS).use { st ->
            st.bind(qso)
            st.setString(COLUMNS.size + 1, qso.uid.ifBlank { UUID.randomUUID().toString() })
            st.executeUpdate()
            return st.generatedKeys.use { if (it.next()) it.getLong(1) else 0 }
        }
    }

    private fun PreparedStatement.bind(q: Qso) {
        val values = listOf<Any?>(
            q.call.uppercase(), q.timeUtc, q.band, q.mode, q.freqMhz, q.rstSent, q.rstRcvd,
            q.name, q.qth, q.country, q.locator, q.lat, q.lon, q.distanceKm, q.bearing,
            q.power, if (q.qslSent) 1 else 0, if (q.qslRcvd) 1 else 0, q.comment,
            q.myCall, q.myLocator, q.createdAt, q.updatedAt, Adif.encodeFields(q.adif),
            q.audio, if (q.pendingLookup) 1 else 0,
        )
        values.forEachIndexed { i, v ->
            when (v) {
                null -> setNull(i + 1, Types.REAL)
                is String -> setString(i + 1, v)
                is Long -> setLong(i + 1, v)
                is Int -> setInt(i + 1, v)
                is Double -> setDouble(i + 1, v)
            }
        }
    }

    private fun ResultSet.dbl(col: String): Double? = getDouble(col).let { if (wasNull()) null else it }
    private fun ResultSet.str(col: String): String = getString(col) ?: ""

    private fun ResultSet.toQso() = Qso(
        id = getLong("id"),
        call = str("call"),
        timeUtc = getLong("time_utc"),
        band = str("band"), mode = str("mode"), freqMhz = str("freq"),
        rstSent = str("rst_sent"), rstRcvd = str("rst_rcvd"),
        name = str("name"), qth = str("qth"), country = str("country"), locator = str("locator"),
        lat = dbl("lat"), lon = dbl("lon"), distanceKm = dbl("distance_km"), bearing = dbl("bearing"),
        power = str("power"),
        qslSent = getInt("qsl_sent") == 1, qslRcvd = getInt("qsl_rcvd") == 1,
        comment = str("comment"),
        myCall = str("my_call"), myLocator = str("my_locator"),
        createdAt = getLong("created_at"), updatedAt = getLong("updated_at"),
        adif = Adif.decodeFields(getString("adif_extra")),
        audio = str("audio"),
        pendingLookup = getInt("pending_lookup") == 1,
        uid = str("uid"),
    )

    companion object {
        fun search(list: List<Qso>, query: String): List<Qso> = ru.r3xed.qsolog.data.searchQsos(list, query)

        private val COLUMNS = listOf(
            "call", "time_utc", "band", "mode", "freq", "rst_sent", "rst_rcvd",
            "name", "qth", "country", "locator", "lat", "lon", "distance_km", "bearing",
            "power", "qsl_sent", "qsl_rcvd", "comment", "my_call", "my_locator", "created_at", "updated_at",
            "adif_extra", "audio", "pending_lookup",
        )
    }
}

/**
 * Settings in a properties file in the data folder.
 * The QRZ.ru password goes to the system keychain (macOS Keychain, Windows Credential Manager);
 * if the keychain is unavailable it falls back to the settings file.
 */
const val LOG_PANE_MIN = 300
const val LOG_PANE_MAX = 900

class Settings {
    private val file = File(AppDirs.data, "settings.properties")
    private val props = Properties().apply { if (file.exists()) file.inputStream().use { load(it) } }
    // A test or screenshot run with its own data folder must not touch the real keychain.
    private val keyring: Keyring? = if (System.getProperty("qsolog.data") != null) null else try { Keyring.create() } catch (e: Exception) { null }

    private fun get(key: String, def: String = "") = props.getProperty(key, def)

    /** Plain text settings of 2.9.1 (filters, backups, activation, cluster alerts): one key each. */
    fun text(key: String, def: String = ""): String = get(key, def)
    fun putText(key: String, value: String) = put(key, value)

    /** This computer's HAMLOG connection (see ru.r3xed.qsolog.data.Hamlog): in the keychain, never in the settings sync. */
    @Synchronized
    fun hamlogLink(): String = loadPassword(account = "hamlog_link", key = "hamlog_link")
    @Synchronized
    fun saveHamlogLink(l: ru.r3xed.qsolog.data.Hamlog.Link?) = savePassword(l?.encode().orEmpty(), account = "hamlog_link", key = "hamlog_link")
    private fun put(key: String, value: String) {
        props.setProperty(key, value)
        file.outputStream().use { props.store(it, "QSO Log") }
    }

    private fun loadPassword(account: String = ACCOUNT, key: String = "qrz_password"): String =
        keyring?.let { try { it.getPassword(SERVICE, account) } catch (e: Exception) { null } } ?: get(key)

    private fun savePassword(pw: String, account: String = ACCOUNT, key: String = "qrz_password") {
        val ring = keyring
        if (ring != null) {
            try {
                if (pw.isEmpty()) ring.deletePassword(SERVICE, account) else ring.setPassword(SERVICE, account, pw)
                if (props.containsKey(key)) { props.remove(key); put("qrz_login", get("qrz_login")) }
                return
            } catch (e: Exception) {
                if (pw.isEmpty()) return
            }
        }
        put(key, pw)
    }

    // ---------- the settings through a Google Table of their own (see ru.r3xed.qsolog.data.SettingsSync) ----------

    var settingsSyncOn: Boolean
        get() = get("settings_sync_on", "false") == "true"
        set(v) = put("settings_sync_on", v.toString())
    /** The accounts of outside services go to the table too (they are then kept in the cloud). */
    var settingsSyncCreds: Boolean
        get() = get("settings_sync_creds", "false") == "true"
        set(v) = put("settings_sync_creds", v.toString())
    var settingsSyncUrl: String
        get() = get("settings_sync_url")
        set(v) = put("settings_sync_url", v)
    var settingsSyncStamp: String
        get() = get("settings_sync_stamp")
        set(v) = put("settings_sync_stamp", v)
    var settingsSyncHash: String
        get() = get("settings_sync_hash")
        set(v) = put("settings_sync_hash", v)
    var settingsSyncStatus: String
        get() = get("settings_sync_status")
        set(v) = put("settings_sync_status", v)
    /** This computer's name in the table: which device wrote the settings last. */
    val settingsSyncDevice: String
        get() = get("settings_sync_device").ifBlank { ("pc-" + java.util.UUID.randomUUID().toString().take(8)).also { put("settings_sync_device", it) } }

    /** Where each password is kept in the keychain (the online logs' keys are under their own names). */
    private fun secretAccount(key: String) = when (key) {
        "qrz_password" -> ACCOUNT
        "qrz_site_password" -> SITE_ACCOUNT
        "qrzcom_password" -> COM_ACCOUNT
        "hamqth_password" -> HAMQTH_ACCOUNT
        "qrzcom_xml_password" -> COM_XML_ACCOUNT
        "qrzcq_password" -> QRZCQ_ACCOUNT
        else -> key
    }

    /** Every setting as text, the passwords and keys too (the sync then leaves out what it must). */
    @Synchronized
    fun syncSnapshot(): Map<String, String> {
        val plain = props.stringPropertyNames().associateWith { props.getProperty(it).orEmpty() }
        val secrets = ru.r3xed.qsolog.data.SettingsSync.SECRET_KEYS.associateWith { loadPassword(secretAccount(it), it) }.filterValues { it.isNotEmpty() }
        return plain + secrets
    }

    /** Writes the table's settings here: the plain ones to the file, the passwords to the keychain. */
    @Synchronized
    fun applySync(m: Map<String, String>) {
        m.forEach { (k, v) ->
            if (k in ru.r3xed.qsolog.data.SettingsSync.SECRET_KEYS) savePassword(v, secretAccount(k), k) else props.setProperty(k, v)
        }
        file.outputStream().use { props.store(it, "QSO Log") }
    }

    /** CAT: the transceiver's frequency, mode and S-meter (see ru.r3xed.qsolog.cat). */
    var cat: ru.r3xed.qsolog.cat.CatConfig
        get() = ru.r3xed.qsolog.cat.CatConfig.fromMap(
            ru.r3xed.qsolog.cat.CatConfig.KEYS.associateWith { props.getProperty(it) } +
                (ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD to lanPassword),
            ru.r3xed.qsolog.cat.CatLinkType.SERIAL,
        )
        set(v) {
            val m = v.toMap()
            (m - ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD).forEach { (k, x) -> props.setProperty(k, x) }
            file.outputStream().use { props.store(it, "QSO Log") }
            // The radio's network password goes to the keychain, as the other passwords; written only when it changes.
            val pw = m[ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD].orEmpty()
            if (pw != lanPassword) {
                savePassword(pw, account = ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD, key = ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD)
                lanPassword = pw
            }
        }

    private var lanPassword: String = loadPassword(account = ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD, key = ru.r3xed.qsolog.cat.CatConfig.LAN_PASSWORD)

    /** Contacts from WSJT-X, JTDX, MSHV over UDP (see ru.r3xed.qsolog.digi). */
    /** The DX cluster: node, login, tuning the radio from a spot (see ru.r3xed.qsolog.data.DxClusterConfig). */
    var dxCluster: ru.r3xed.qsolog.data.DxClusterConfig
        get() = ru.r3xed.qsolog.data.DxClusterConfig.fromMap(ru.r3xed.qsolog.data.DxClusterConfig.KEYS.associateWith { props.getProperty(it) })
        set(v) {
            v.toMap().forEach { (k, x) -> props.setProperty(k, x) }
            file.outputStream().use { props.store(it, "QSO Log") }
        }

    var fldigi: ru.r3xed.qsolog.digi.FldigiConfig
        get() = ru.r3xed.qsolog.digi.FldigiConfig.fromMap(ru.r3xed.qsolog.digi.FldigiConfig.KEYS.associateWith { props.getProperty(it) })
        set(v) {
            v.toMap().forEach { (k, x) -> props.setProperty(k, x) }
            file.outputStream().use { props.store(it, "QSO Log") }
        }

    var digi: ru.r3xed.qsolog.digi.DigiConfig
        get() = ru.r3xed.qsolog.digi.DigiConfig.fromMap(ru.r3xed.qsolog.digi.DigiConfig.KEYS.associateWith { props.getProperty(it) })
        set(v) {
            v.toMap().forEach { (k, x) -> props.setProperty(k, x) }
            file.outputStream().use { props.store(it, "QSO Log") }
        }

    /**
     * The online logbooks' accounts: the e-mail, the TQSL location and path in the settings file; the keys and the
     * password in the system keychain (each under its own name), or the settings file when there is no keychain.
     */
    fun loadOnline(): ru.r3xed.qsolog.data.OnlineConfig = ru.r3xed.qsolog.data.OnlineConfig.from(
        ru.r3xed.qsolog.data.OnlineConfig.PUBLIC_KEYS.associateWith { get(it) } +
            ru.r3xed.qsolog.data.OnlineConfig.SECRET_KEYS.associateWith { loadPassword(account = it, key = it) },
    )

    fun saveOnline(c: ru.r3xed.qsolog.data.OnlineConfig) {
        val old = ru.r3xed.qsolog.data.OnlineConfig.OLD_KEYS
        c.publicMap().forEach { (k, v) -> props.setProperty(k, v.trim()) }
        old.forEach(props::remove)
        file.outputStream().use { props.store(it, "QSO Log") }
        c.secretMap().forEach { (k, v) -> savePassword(v.trim(), account = k, key = k) }
        keyring?.let { ring -> old.forEach { k -> runCatching { ring.deletePassword(SERVICE, k) } } }
    }

    private var cachedPassword: String? = null
    private var cachedSitePassword: String? = null
    private var cachedComPassword: String? = null
    private var cachedHamqthPassword: String? = null
    private var cachedQrzcqPassword: String? = null
    private var cachedComXmlPassword: String? = null

    /** Everything except the password, which may wait on a keychain prompt; read it with [password]. */
    fun load() = StationSettings(
        myCall = get("my_call"),
        myLocator = get("my_locator"),
        myQth = get("my_qth"),
        qrzLogin = get("qrz_login"),
        qrzPassword = cachedPassword.orEmpty(),
        qrzSiteEmail = get("qrz_site_email"),
        qrzSitePassword = cachedSitePassword.orEmpty(),
        qrzComXmlLogin = get("qrzcom_xml_login"),
        qrzComXmlPassword = cachedComXmlPassword.orEmpty(),
        qrzComLogin = get("qrzcom_login"),
        qrzComPassword = cachedComPassword.orEmpty(),
        hamqthLogin = get("hamqth_login"),
        hamqthPassword = cachedHamqthPassword.orEmpty(),
        qrzcqLogin = get("qrzcq_login"),
        qrzcqPassword = cachedQrzcqPassword.orEmpty(),
        power = get("my_power"),
        station = AdifLabels.MINE.keys.associateWith { get("station_$it") }.filterValues { it.isNotEmpty() },
    )

    fun password(): String = cachedPassword ?: loadPassword().also { cachedPassword = it }
    fun sitePassword(): String = cachedSitePassword ?: loadPassword(SITE_ACCOUNT, "qrz_site_password").also { cachedSitePassword = it }
    fun comPassword(): String = cachedComPassword ?: loadPassword(COM_ACCOUNT, "qrzcom_password").also { cachedComPassword = it }
    fun hamqthPassword(): String = cachedHamqthPassword ?: loadPassword(HAMQTH_ACCOUNT, "hamqth_password").also { cachedHamqthPassword = it }
    fun comXmlPassword(): String = cachedComXmlPassword ?: loadPassword(COM_XML_ACCOUNT, "qrzcom_xml_password").also { cachedComXmlPassword = it }
    fun qrzcqPassword(): String = cachedQrzcqPassword ?: loadPassword(QRZCQ_ACCOUNT, "qrzcq_password").also { cachedQrzcqPassword = it }

    fun save(s: StationSettings) {
        props.setProperty("my_call", s.myCall.trim().uppercase())
        props.setProperty("my_locator", s.myLocator.trim())
        props.setProperty("my_qth", s.myQth.trim())
        props.setProperty("my_power", s.power.trim())
        for (key in AdifLabels.MINE.keys) props.setProperty("station_$key", s.station[key].orEmpty().trim())
        props.setProperty("qrz_site_email", s.qrzSiteEmail.trim())
        props.setProperty("qrzcom_login", s.qrzComLogin.trim())
        props.setProperty("qrzcom_xml_login", s.qrzComXmlLogin.trim())
        props.setProperty("hamqth_login", s.hamqthLogin.trim())
        props.setProperty("qrzcq_login", s.qrzcqLogin.trim())
        put("qrz_login", s.qrzLogin.trim())
        if (cachedSitePassword != null && s.qrzSitePassword != cachedSitePassword) {
            cachedSitePassword = s.qrzSitePassword
            savePassword(s.qrzSitePassword, SITE_ACCOUNT, "qrz_site_password")
        }
        if (cachedHamqthPassword != null && s.hamqthPassword != cachedHamqthPassword) {
            cachedHamqthPassword = s.hamqthPassword
            savePassword(s.hamqthPassword, HAMQTH_ACCOUNT, "hamqth_password")
        }
        if (cachedQrzcqPassword != null && s.qrzcqPassword != cachedQrzcqPassword) {
            cachedQrzcqPassword = s.qrzcqPassword
            savePassword(s.qrzcqPassword, QRZCQ_ACCOUNT, "qrzcq_password")
        }
        if (cachedComXmlPassword != null && s.qrzComXmlPassword != cachedComXmlPassword) {
            cachedComXmlPassword = s.qrzComXmlPassword
            savePassword(s.qrzComXmlPassword, COM_XML_ACCOUNT, "qrzcom_xml_password")
        }
        if (cachedComPassword != null && s.qrzComPassword != cachedComPassword) {
            cachedComPassword = s.qrzComPassword
            savePassword(s.qrzComPassword, COM_ACCOUNT, "qrzcom_password")
        }
        // Until the stored password has been read, an empty field means "not loaded yet", not "cleared".
        if (cachedPassword != null && s.qrzPassword != cachedPassword) {
            cachedPassword = s.qrzPassword
            savePassword(s.qrzPassword)
        }
    }

    var lastBand: String
        get() = get("last_band", "20m")
        set(v) = put("last_band", v)
    var lastMode: String
        get() = get("last_mode", "SSB")
        set(v) = put("last_mode", v)
    var lastFreq: String
        get() = get("last_freq")
        set(v) = put("last_freq", v)
    var lastPower: String
        get() = get("last_power")
        set(v) = put("last_power", v)

    /** Keys the user gave the actions (see ru.r3xed.qsolog.keys.KeyMap.encode). */
    var keymap: String
        get() = get("keymap")
        set(v) = put("keymap", v)

    /** Telegraph on the DTR or RTS line of a COM port (see ru.r3xed.qsolog.cw). */
    var cw: ru.r3xed.qsolog.cw.CwConfig
        get() = ru.r3xed.qsolog.cw.CwConfig.fromMap(ru.r3xed.qsolog.cw.CwConfig.KEYS.associateWith { props.getProperty(it) })
        set(v) {
            v.toMap().forEach { (k, x) -> props.setProperty(k, x) }
            file.outputStream().use { props.store(it, "QSO Log") }
        }

    /** Programs started together with QSO-LOG (see ru.r3xed.qsolog.data.StartApps.encode). */
    var startApps: String
        get() = get("start_apps")
        set(v) = put("start_apps", v)

    /** The radio's last frequency on each band, "20m=14025000,40m=7074000". */
    var bandMemory: String
        get() = get("cat_band_memory")
        set(v) = put("cat_band_memory", v)

    /** The tuning step of the transceiver panel, Hz. */
    var tuneStep: Int
        get() = get("cat_tune_step").toIntOrNull() ?: 100
        set(v) = put("cat_tune_step", v.toString())

    /** Bands and modes shown as buttons in the contact card. */
    var enabledBands: Set<String>
        get() = props.getProperty("enabled_bands")?.let(::splitSet)?.takeIf { s -> s.any { it in BANDS } } ?: DEFAULT_BANDS.toSet()
        set(v) = put("enabled_bands", v.joinToString(","))
    var enabledModes: Set<String>
        get() = props.getProperty("enabled_modes")?.let(::splitSet)?.takeIf { s -> s.any { it in MODES } } ?: DEFAULT_MODES.toSet()
        set(v) = put("enabled_modes", v.joinToString(","))

    /** Second lookup source: country and region by prefix from HamQTH (free, no account). On by default. */
    /** Interface language code: "system", "ru" or "en" (see ru.r3xed.qsolog.Lang). */
    var language: String
        // An update of a set-up app keeps Russian (it was the only language); a new install follows the system.
        get() = props.getProperty("language") ?: if (props.containsKey("my_call")) "ru" else "system"
        set(v) = put("language", v)

    /** Time of a new contact: when the card was opened (false) or when it is saved (true). */
    var timeOnSave: Boolean
        get() = get("time_on_save", "false") == "true"
        set(v) = put("time_on_save", v.toString())

    /** The first-start setup has been shown (finished or put off). */
    var welcomeDone: Boolean
        get() = get("welcome_done", "false") == "true"
        set(v) = put("welcome_done", v.toString())

    /** The version whose "Что нового" has been shown; empty — none yet. */
    var whatsNewSeen: String
        get() = get("whats_new_seen", "")
        set(v) = put("whats_new_seen", v)

    /** A newer version is looked for at every start (on since 2.7). */
    var autoUpdateCheck: Boolean
        get() = get("auto_update_check", "true").toBoolean()
        set(v) = put("auto_update_check", v.toString())

    /** "Мои станции" (see ru.r3xed.qsolog.data.MyStations.encode) and the one in work. */
    /** "Мои трансиверы" (see ru.r3xed.qsolog.cat.RigProfiles); their network passwords go with the other passwords. */
    var rigProfiles: ru.r3xed.qsolog.cat.RigProfiles.State
        get() = ru.r3xed.qsolog.cat.RigProfiles.State(
            get("rig_profiles", "").let { t -> if (t.isEmpty()) emptyList() else ru.r3xed.qsolog.cat.RigProfiles.decode(t, loadPassword("rig_profile_passwords", "rig_profile_passwords")) },
            get("rig_profile", ""),
        )
        set(v) {
            val old = get("rig_profiles", "")
            put("rig_profiles", ru.r3xed.qsolog.cat.RigProfiles.encode(v.list))
            put("rig_profile", v.active)
            val pw = ru.r3xed.qsolog.cat.RigProfiles.passwords(v.list)
            // The keychain is asked only by those who have a password there to keep or to clear.
            if (pw.isNotEmpty() || (old.isNotEmpty() && loadPassword("rig_profile_passwords", "rig_profile_passwords").isNotEmpty())) savePassword(pw, "rig_profile_passwords", "rig_profile_passwords")
        }

    var stations: String
        get() = get("my_stations", "")
        set(v) = put("my_stations", v)
    var activeStation: String
        get() = get("my_station_active", "")
        set(v) = put("my_station_active", v)

    /** The version whose "Доступна версия" window was closed: it is not offered again at start. */
    var updateDismissed: String
        get() = get("update_dismissed", "")
        set(v) = put("update_dismissed", v)

    var hamqthEnabled: Boolean
        get() = get("hamqth_enabled", "true") == "true"
        set(v) = put("hamqth_enabled", v.toString())

    /** The log as a table over the whole window (see [ru.r3xed.qsolog.ui.LogTable]). */
    // On by default since 3.6; what the user chose before or chooses later is kept (the key is written only then).
    var tableMode: Boolean
        get() = get("table_mode", "true") == "true"
        set(v) = put("table_mode", v.toString())

    /** «Компактная карточка QSO»: the wide and low card over the table. */
    var compactCard: Boolean
        get() = get("compact_card", "true") == "true"
        set(v) = put("compact_card", v.toString())

    /** The margin around the table's text, % of the letter's size: 0–50 (see [ru.r3xed.qsolog.ui.TableGap]). */
    var tableGap: Int
        get() = get("table_gap").toIntOrNull() ?: ru.r3xed.qsolog.ui.TableGap.DEFAULT
        set(v) = put("table_gap", v.toString())

    /** The table's columns, in order: [ru.r3xed.qsolog.ui.TableColumn] names, comma-separated; empty — the defaults. */
    var tableColumns: String
        get() = get("table_columns")
        set(v) = put("table_columns", v)

    /** The table's sort ("CALL" or "-DATE": "-" — descending) and grouping (a column name, empty — none). */
    var tableSort: String
        get() = get("table_sort", "-DATE")
        set(v) = put("table_sort", v)
    var tableGroup: String
        get() = get("table_group")
        set(v) = put("table_group", v)

    /** The log shows two-line rows (Esc on «Готов к записи» switches). */
    /**
     * "Отдельное окно: карточка QSO" / "… DX-кластер": each opens in a window of its own, apart (wish 07.12.2026).
     * Before 3.4 one switch "separate_windows" did both: it is the default of each.
     */
    var separateCard: Boolean
        get() = get("separate_card", get("separate_windows", "false")) == "true"
        set(v) = put("separate_card", v.toString())
    var separateDx: Boolean
        get() = get("separate_dx", get("separate_windows", "false")) == "true"
        set(v) = put("separate_dx", v.toString())

    /** The transceiver panel's S-meter as a dial with a needle. */
    /** "Простой интерфейс": the rarely used menu items are hidden until their feature is in use; this device only. */
    var simpleUi: Boolean
        get() = get("ui_simple", "false") == "true"
        set(v) = put("ui_simple", v.toString())
    var analogMeter: Boolean
        get() = get("analog_meter", "false") == "true"
        set(v) = put("analog_meter", v.toString())

    /** The cluster's band and mode follow the radio (CAT). */
    var dxFollowRig: Boolean
        get() = get("dxc_follow_rig", "false") == "true"
        set(v) = put("dxc_follow_rig", v.toString())

    var compactLog: Boolean
        get() = get("compact_log", "false") == "true"
        set(v) = put("compact_log", v.toString())

    /** A station worked before fills the card from its latest contact in the log instead of the callbooks. */
    var infoFromLog: Boolean
        get() = get("info_from_log", "false") == "true"
        set(v) = put("info_from_log", v.toString())
    /** "Только имя": the callbooks' name goes into the card without the patronymic and the surname. */
    /** "Латиница": the callbooks' answers in Latin letters. */
    var latinLookup: Boolean
        get() = get("lookup_latin", "false") == "true"
        set(v) = put("lookup_latin", v.toString())

    var nameOnly: Boolean
        get() = get("name_only", "false") == "true"
        set(v) = put("name_only", v.toString())
    /** "Масштаб интерфейса" in percent: 100, 85 or 70 (UiScale.DESKTOP). */
    var uiScale: Int
        get() = get("ui_scale", "100").toIntOrNull() ?: 100
        set(v) = put("ui_scale", v.toString())

    /** Last ЕРМАК / Cabrillo export: format name, CONTEST code, CATEGORY-OPERATOR. */
    /** ADIF export encoding: UTF-8 (most programs and sites) or Windows-1251 (LogHX, UR5EQF). */
    /** Stations looked up but not logged are kept in the search history (off until switched on). */
    var searchHistory: Boolean
        get() = get("search_history", "0") == "1"
        set(v) = put("search_history", if (v) "1" else "0")
    var adifUtf8: Boolean
        get() = get("adif_utf8", "1") == "1"
        set(v) = put("adif_utf8", if (v) "1" else "0")
    var contestFormat: String
        get() = get("contest_format", "ERMAK")
        set(v) = put("contest_format", v)
    var contestCode: String
        get() = get("contest_code")
        set(v) = put("contest_code", v)
    /** The other lines of the contest report's header ([ru.r3xed.qsolog.data.Cabrillo.Header.extras]). */
    var contestExtras: String
        get() = get("contest_extras")
        set(v) = put("contest_extras", v)

    var contestOperator: String
        get() = get("contest_operator", "SINGLE-OP")
        set(v) = put("contest_operator", v)

    /** Contest mode: the number the next contest contact sends (its STX_STRING). */
    var contestSerial: Int
        get() = get("contest_serial", "1").toIntOrNull()?.coerceAtLeast(1) ?: 1
        set(v) = put("contest_serial", v.toString())

    /** Contest mode: send the same code with every contact (a region, a zone: "MO69", "16") instead of a serial. */
    var contestSentFixed: Boolean
        get() = get("contest_sent_fixed", "false") == "true"
        set(v) = put("contest_sent_fixed", v.toString())
    var contestSentText: String
        get() = get("contest_sent_text")
        set(v) = put("contest_sent_text", v)

    /** Contest mode: the QTH locators are exchanged too (VHF contests): two more fields in the card. */
    var contestGrids: Boolean
        get() = get("contest_grids", "false") == "true"
        set(v) = put("contest_grids", v.toString())
    /** The locator the contest card sends, when it differs from the station's (a portable QTH); empty — the station's. */
    var contestMyLocator: String
        get() = get("contest_my_locator")
        set(v) = put("contest_my_locator", v)

    /** Contest card: the RST fields are shown (else folded into one line). */
    var contestRstShown: Boolean
        get() = get("contest_rst_shown", "true") == "true"
        set(v) = put("contest_rst_shown", v.toString())

    /** Contest card: the participants list on the right is shown. */
    var contestParticipants: Boolean
        get() = get("contest_participants", "true") == "true"
        set(v) = put("contest_participants", v.toString())

    /** The log's width beside the card, dp at text scale 1 (dragged by the divider); 460 by default. */
    var logPaneWidth: Int
        get() = get("log_pane_width", "460").toIntOrNull()?.coerceIn(LOG_PANE_MIN, LOG_PANE_MAX) ?: 460
        set(v) = put("log_pane_width", v.coerceIn(LOG_PANE_MIN, LOG_PANE_MAX).toString())

    /** Table sync: the address of the Apps Script web app (…/exec) and what the computer remembers between syncs. */
    var sheetUrl: String
        get() = get("sheet_url")
        set(v) = put("sheet_url", v)
    var sheetSince: String
        get() = get("sheet_since")
        set(v) = put("sheet_since", v)
    var sheetLastPush: Long
        get() = get("sheet_last_push", "0").toLongOrNull() ?: 0
        set(v) = put("sheet_last_push", v.toString())
    var sheetStatus: String
        get() = get("sheet_status")
        set(v) = put("sheet_status", v)

    /** Colour theme: "system" (follow the OS), "light" or "dark". */
    var theme: String
        get() = get("theme", "system")
        set(v) = put("theme", v)

    /** The colours of the user's own theme ([ru.r3xed.qsolog.data.CustomTheme.encode]). */
    var customTheme: String
        get() = get("custom_theme", "")
        set(v) = put("custom_theme", v)

    /** The contrast outline of the input field with the cursor. */
    var focusRing: Boolean
        get() = get("focus_ring", "false") == "true"
        set(v) = put("focus_ring", v.toString())

    /** "Максимальный контраст" of the interface. */
    var highContrast: Boolean
        get() = get("high_contrast", "false") == "true"
        set(v) = put("high_contrast", v.toString())

    private fun splitSet(s: String) = s.split(',').map { it.trim() }.filter { it.isNotEmpty() }.toSet()

    private companion object {
        const val SERVICE = "QSO Log"
        const val ACCOUNT = "qrz.ru"
        /** The site's own login (e-mail), separate from the XML API one. */
        const val SITE_ACCOUNT = "www.qrz.ru"
        /** QRZ.com login (callsign or e-mail). */
        const val COM_ACCOUNT = "www.qrz.com"
        const val HAMQTH_ACCOUNT = "www.hamqth.com"
        const val QRZCQ_ACCOUNT = "www.qrzcq.com"
        const val COM_XML_ACCOUNT = "xmldata.qrz.com"
    }
}
