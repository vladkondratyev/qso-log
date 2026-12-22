package ru.r3xed.qsolog

import java.io.File

/**
 * The short command `qso-log-cli` on a Mac (in Linux and Windows the packages bring it): a three-line script in
 * /usr/local/bin. macOS asks for the administrator's password itself when the folder needs it; the program never sees it.
 */
object MacCommand {
    private val FILE = File("/usr/local/bin/qso-log-cli")

    fun script(app: String) = "#!/bin/sh\n# QSO-LOG\nexec " + quote(app) + " --cli \"\$@\"\n"
    private fun quote(s: String) = "'" + s.replace("'", "'\\''") + "'"

    /** This program's executable when it is an installed one: not Gradle's Java, not a DMG window, not macOS's quarantine copy. */
    fun app(path: String? = ProcessHandle.current().info().command().orElse(null)): String? =
        path?.takeIf { it.endsWith("/Contents/MacOS/QSO-LOG") && !it.startsWith("/Volumes/") && "/AppTranslocation/" !in it }

    fun installed(): Boolean = app()?.let { runCatching { FILE.readText() == script(it) }.getOrDefault(false) } == true

    /** What to tell the user. Slow (a password window): not on the main thread. */
    fun install(): String {
        val app = app() ?: return tr("Сначала перенесите QSO-LOG в «Программы» и запустите оттуда")
        if (FILE.exists() && runCatching { "# QSO-LOG" !in FILE.readText() }.getOrDefault(true)) return tr("Файл %s уже есть, и он не от QSO-LOG", FILE.path)
        val done = tr("Готово. Откройте новое окно Терминала: qso-log-cli help")
        if (FILE.parentFile.canWrite() && runCatching { FILE.writeText(script(app)); FILE.setExecutable(true, false) }.getOrDefault(false)) return done
        val tmp = File.createTempFile("qso-log-cli", ".sh").apply { writeText(script(app)) }
        return try {
            val sh = "mkdir -p /usr/local/bin && cp " + quote(tmp.path) + " " + quote(FILE.path) + " && chmod 755 " + quote(FILE.path)
            val p = ProcessBuilder("osascript", "-e", "do shell script \"" + sh.replace("\\", "\\\\").replace("\"", "\\\"") + "\" with administrator privileges").redirectErrorStream(true).start()
            val said = p.inputStream.bufferedReader().readText()
            when {
                p.waitFor() == 0 -> done
                "-128" in said -> tr("Отменено")
                else -> tr("Не получилось: %s", said.trim().take(200))
            }
        } finally {
            tmp.delete()
        }
    }
}
