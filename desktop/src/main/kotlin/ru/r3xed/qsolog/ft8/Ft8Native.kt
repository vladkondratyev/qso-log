package ru.r3xed.qsolog.ft8

import ru.r3xed.qsolog.tr
import java.io.File

/** ft8_lib (MIT) through JNI, the same code as on the phone. Built by desktop/ft8/build-native.sh. One call at a time. */
object Ft8Native {
    private external fun decode(sound: FloatArray, ft4: Boolean): Array<String>?
    private external fun encode(text: String, hz: Float, ft4: Boolean, rate: Int): FloatArray?

    /** Why there is no decoder here (an unusual system); null — it is ready. */
    val problem: String? by lazy { runCatching(::load).exceptionOrNull()?.let { tr("Декодер FT8 не запустился: %s", it.message ?: it.javaClass.simpleName) } }

    private fun load() {
        val os = System.getProperty("os.name").lowercase()
        val arch = when (System.getProperty("os.arch").lowercase()) { "amd64", "x86_64" -> "x64"; "aarch64", "arm64" -> "arm64"; else -> "?" }
        val path = when {
            "mac" in os -> "macos/libqsoft8.dylib"
            "win" in os -> "windows-$arch/qsoft8.dll"
            else -> "linux-$arch/libqsoft8.so"
        }
        val bytes = Ft8Native::class.java.getResourceAsStream("/ft8/$path")?.use { it.readBytes() } ?: throw Exception(tr("для этой системы его нет (%s)", System.getProperty("os.name") + " " + System.getProperty("os.arch")))
        // A file of one's own for each run: another copy of the program may be using its own.
        val f = File.createTempFile("qsoft8", path.substringAfterLast('.').let { ".$it" })
        f.deleteOnExit()
        f.writeBytes(bytes)
        System.load(f.absolutePath)
    }

    @Synchronized
    fun decode(slotMs: Long, sound: FloatArray, ft4: Boolean): List<Ft8Decode> {
        if (problem != null) return emptyList()
        return decode(sound, ft4).orEmpty().mapNotNull { l ->
            val p = l.split('\t', limit = 4)
            if (p.size == 4) Ft8Decode(slotMs, p[0].toInt(), p[1].toInt(), p[2].toInt(), p[3].trim()) else null
        }.sortedBy { it.hz }
    }

    /** The sound of a message: for checking the decoder only, the computer does not transmit. */
    @Synchronized
    internal fun sound(text: String, hz: Int, ft4: Boolean, rate: Int): FloatArray? = if (problem != null) null else encode(text, hz.toFloat(), ft4, rate)
}
