package ru.r3xed.qsolog.ft8

/** ft8_lib (MIT) through JNI. One call at a time. */
object Ft8Native {
    init { System.loadLibrary("qsoft8") }
    private external fun decode(sound: FloatArray, ft4: Boolean): Array<String>?
    private external fun encode(text: String, hz: Float, ft4: Boolean, rate: Int): FloatArray?

    @Synchronized
    fun decode(slotMs: Long, sound: FloatArray, ft4: Boolean): List<Ft8Decode> = decode(sound, ft4).orEmpty().mapNotNull { l ->
        val p = l.split('\t', limit = 4)
        if (p.size == 4) Ft8Decode(slotMs, p[0].toInt(), p[1].toInt(), p[2].toInt(), p[3].trim()) else null
    }.sortedBy { it.hz }

    /** Null: the message cannot be sent (two long callsigns in one). */
    @Synchronized
    fun sound(text: String, hz: Int, ft4: Boolean, rate: Int): FloatArray? = encode(text, hz.toFloat(), ft4, rate)
}
