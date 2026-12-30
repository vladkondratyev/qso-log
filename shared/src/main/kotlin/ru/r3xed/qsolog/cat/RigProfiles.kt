package ru.r3xed.qsolog.cat

import ru.r3xed.qsolog.cw.CwConfig
import ru.r3xed.qsolog.data.MiniJson
import ru.r3xed.qsolog.tr

/**
 * "Мои трансиверы" (GitHub #26): an HF and a VHF radio kept side by side and switched with one key; one is on the link at
 * a time. The radio in work lives in [CatConfig] and [CwConfig], where the rest of the app reads it; its entry here is
 * brought up to date when another one takes over. [values]: only what belongs to a radio ([KEYS]) — the model, the port,
 * the key's and PTT's lines; what the card takes, the messages and the speed are common to all.
 */
data class RigProfile(val id: String, val title: String = "", val values: Map<String, String> = emptyMap())

object RigProfiles {
    private val CAT_KEYS = setOf(
        "cat_rig", "cat_civ", "cat_baud", "cat_link", "cat_device", "cat_host", "cat_port", "cat_icom_lan", "cat_lan_user",
        CatConfig.LAN_PASSWORD, "cat_rts", "cat_omnirig", "cat_transverters",
    )
    private val CW_KEYS = setOf(
        "cw_via", "cw_daemon", "cw_device", "cw_line", "cw_invert", "cw_ptt", "cw_ptt_lead", "cw_ptt_tail", "cw_ptt_device", "cw_ptt_line",
    )
    val KEYS: Set<String> = CAT_KEYS + CW_KEYS

    fun of(id: String, title: String, cat: CatConfig, cw: CwConfig) = RigProfile(id, title, (cat.toMap() + cw.toMap()).filterKeys { it in KEYS })

    /** [cat] with the radio of [p] in it; what [p] does not know stays. */
    fun cat(cat: CatConfig, p: RigProfile): CatConfig = CatConfig.fromMap(cat.toMap() + p.values.filterKeys { it in CAT_KEYS }, cat.link)

    fun cw(cw: CwConfig, p: RigProfile): CwConfig = CwConfig.fromMap(cw.toMap() + p.values.filterKeys { it in CW_KEYS })

    /** The user's name of the radio, else its model. */
    fun name(p: RigProfile): String = p.title.trim().ifEmpty { Rigs.title(Rigs.byName(p.values["cat_rig"].orEmpty())) }

    /** The list for the plain settings: without the radios' network passwords, which go apart ([passwords]). */
    fun encode(list: List<RigProfile>): String =
        if (list.isEmpty()) "" else MiniJson.encode(list.map { mapOf("id" to it.id, "title" to it.title, "values" to it.values - CatConfig.LAN_PASSWORD) })

    /** The network passwords by the profile's id, for where the app keeps passwords; "" — there are none. */
    fun passwords(list: List<RigProfile>): String =
        list.mapNotNull { p -> p.values[CatConfig.LAN_PASSWORD]?.takeIf { it.isNotEmpty() }?.let { p.id to it } }.toMap().let { if (it.isEmpty()) "" else MiniJson.encode(it) }

    fun decode(text: String, passwords: String = ""): List<RigProfile> {
        val pw = runCatching { MiniJson.parse(passwords) as? Map<*, *> }.getOrNull().orEmpty()
        return runCatching { MiniJson.parse(text) as? List<*> }.getOrNull().orEmpty().mapNotNull { e ->
            val m = e as? Map<*, *> ?: return@mapNotNull null
            val id = (m["id"] as? String)?.ifBlank { null } ?: return@mapNotNull null
            val values = (m["values"] as? Map<*, *>).orEmpty().entries.mapNotNull { (k, v) -> if (k is String && v is String && k in KEYS) k to v else null }.toMap()
            RigProfile(id, m["title"] as? String ?: "", values + (CatConfig.LAN_PASSWORD to (pw[id] as? String).orEmpty()))
        }.distinctBy { it.id }
    }

    /** What the app keeps: the radios ([list] is empty while there is only the one of the settings) and the one in work. */
    data class State(val list: List<RigProfile> = emptyList(), val active: String = "") {
        val current: RigProfile? get() = list.firstOrNull { it.id == active }

        /** The radio in work as it is set now, written into its entry. */
        fun synced(cat: CatConfig, cw: CwConfig): State = copy(list = list.map { if (it.id == active) of(it.id, it.title, cat, cw) else it })

        /** One more radio, starting as a copy of the one in work, which gets an entry of its own if it had none. */
        fun added(newId: String, firstId: String, cat: CatConfig, cw: CwConfig): State {
            val base = if (list.isEmpty()) State(listOf(of(firstId, "", cat, cw)), firstId) else synced(cat, cw)
            return State(base.list + of(newId, tr("Трансивер %s", base.list.size + 1), cat, cw), newId)
        }

        fun renamed(title: String): State = copy(list = list.map { if (it.id == active) it.copy(title = title) else it })

        /** Without [id]; a single one left needs no list. The one in work is not removed: switch first. */
        fun removed(id: String): State = if (id == active) this else list.filter { it.id != id }.let { if (it.size < 2) State() else copy(list = it) }

        fun next(): RigProfile? = if (list.size < 2) null else list[(list.indexOfFirst { it.id == active } + 1).mod(list.size)]
    }
}
