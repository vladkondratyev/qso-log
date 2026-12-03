package ru.r3xed.qsolog.data

/** What the «Обмен по Wi-Fi» window shows. */
sealed interface LanSyncUi {
    data object Idle : LanSyncUi
    /** Waiting: this device's addresses, the port, the one-time code. */
    data class Hosting(val addresses: List<String>, val port: Int, val code: String) : LanSyncUi
    data object Connecting : LanSyncUi
    data class Done(val text: String) : LanSyncUi
    data class Failed(val text: String) : LanSyncUi
}

/** UUIDs the Wi-Fi exchange touched, kept in a file until the Google table has taken them (see [SheetSync.sync]). */
class LanPending(private val file: java.io.File) {
    fun read(): Set<String> = runCatching { file.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toSet() }.getOrDefault(emptySet())

    fun add(uids: Set<String>) {
        if (uids.isEmpty()) return
        runCatching { file.parentFile?.mkdirs(); file.writeText((read() + uids).joinToString("\n")) }
    }

    fun clear() { runCatching { file.delete() } }
}
