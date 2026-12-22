package ru.r3xed.qsolog.menu

import ru.r3xed.qsolog.tr

/** The buttons over the QSO map: which of them are there and in what order, as the user arranged them. */
object MapChips {
    const val CONTACTS = "contacts"
    const val SPOTS = "spots"
    const val GREY = "grey"

    /** All of them, in the usual order. The last four are the layers of the conditions, by their own names. */
    val ALL = listOf(CONTACTS, SPOTS, GREY, "heard", "muf", "drap", "aurora")

    fun title(id: String): String = when (id) {
        CONTACTS -> tr("Связи")
        SPOTS -> tr("Споты кластера")
        GREY -> tr("Серая зона")
        "heard" -> tr("Меня слышат")
        "drap" -> tr("Поглощение")
        "aurora" -> tr("Сияние")
        else -> id.uppercase()
    }

    /** Blank — nobody has changed them; "-" — all are taken away. */
    fun decode(text: String): List<String> = if (text.isBlank()) ALL else text.split(',').filter { it in ALL }.distinct()
    fun encode(ids: List<String>): String = if (ids == ALL) "" else ids.joinToString(",").ifEmpty { "-" }

    fun move(ids: List<String>, id: String, by: Int): List<String> {
        val i = ids.indexOf(id)
        return if (i < 0 || i + by !in ids.indices) ids else ids.toMutableList().apply { add(i + by, removeAt(i)) }
    }
}
