package ru.r3xed.qsolog

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlin.concurrent.thread

/**
 * Windows: the program's classes ready for Java (a CDS archive), which makes the next starts faster. Java takes it only
 * with the same jar at the same path, and the ZIP may be unpacked anywhere, so the program makes it itself: half a minute
 * after the first run, in a process of its own. The Linux packages have it inside (build-linux.sh).
 */
object StartupArchive {
    fun prepare() {
        val archive = File(System.getProperty("qsolog.archive") ?: return).absoluteFile
        thread(isDaemon = true, name = "startup-archive", priority = Thread.MIN_PRIORITY) {
            runCatching { Thread.sleep(30_000); make(archive, File(System.getProperty("java.home"), "bin/java.exe")) }
        }
    }

    /** Nothing is done while the archive is newer than the jar, or where the folder is not ours to write. */
    internal fun make(archive: File, java: File): Boolean {
        val jar = File(archive.parentFile, "qsolog.jar")
        val list = File(archive.parentFile, "startup-classes.txt")
        if (!jar.exists() || !list.exists() || !java.exists() || archive.lastModified() > jar.lastModified()) return false
        val tmp = File(archive.path + ".new")
        try {
            val p = ProcessBuilder(
                java.path, "-XX:MaxRAMPercentage=25", "-Xshare:dump", "-XX:SharedClassListFile=$list", "-XX:SharedArchiveFile=$tmp", "-cp", jar.path,
            ).redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            if (p.waitFor() != 0 || tmp.length() == 0L) return false
            Files.move(tmp.toPath(), archive.toPath(), StandardCopyOption.REPLACE_EXISTING)
            // A jar from an archive may carry a later time than now: the check above must hold next time.
            archive.setLastModified(maxOf(System.currentTimeMillis(), jar.lastModified() + 2000))
            return true
        } finally {
            tmp.delete()
        }
    }
}
