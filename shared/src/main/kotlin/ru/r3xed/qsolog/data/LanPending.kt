package ru.r3xed.qsolog.data

/** UUIDs the Wi-Fi exchange touched, kept in a file until the Google table has taken them (see [SheetSync.sync]). */
class LanPending(private val file: java.io.File) {
    fun read(): Set<String> = runCatching { file.readLines().map { it.trim() }.filter { it.isNotEmpty() }.toSet() }.getOrDefault(emptySet())

    fun add(uids: Set<String>) {
        if (uids.isEmpty()) return
        runCatching { file.parentFile?.mkdirs(); file.writeText((read() + uids).joinToString("\n")) }
    }

    fun clear() { runCatching { file.delete() } }
}
