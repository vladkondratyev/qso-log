package ru.r3xed.qsolog.menu

import ru.r3xed.qsolog.tr

/**
 * A line of the ⋮ menu: a function ([items] is null, [id] of [MenuFn]) or a group with its own lines. [name] is the
 * user's own title, blank — the usual one.
 */
data class MenuEntry(val id: String, val name: String = "", val items: List<MenuEntry>? = null) {
    val isGroup: Boolean get() = items != null
    val title: String get() = name.ifBlank { if (isGroup) MenuLayout.groupTitle(id) else MenuFn.of(id)?.title ?: id }
}

/**
 * The ⋮ menu as the user arranged it. «Настройки» are always the last line and cannot be changed or removed, so nobody
 * can lock themselves out. Every change gives a new layout; a group left without lines disappears.
 */
data class MenuLayout(val entries: List<MenuEntry>) {
    /** The functions in the menu, groups opened. */
    val ids: List<String> get() = entries.flatMap { e -> e.items?.map { it.id } ?: listOf(e.id) }
    val groups: List<MenuEntry> get() = entries.filter { it.isGroup }

    /** The group [id] stands in, null — in the menu itself (or not in it at all). */
    fun groupOf(id: String): MenuEntry? = groups.firstOrNull { g -> g.items!!.any { it.id == id } }
    fun entry(id: String): MenuEntry? = entries.firstOrNull { it.id == id } ?: groups.firstNotNullOfOrNull { g -> g.items!!.firstOrNull { it.id == id } }
    operator fun contains(id: String) = entry(id) != null

    fun remove(id: String): MenuLayout = if (id == MenuFn.SETTINGS) this else MenuLayout(
        entries.filterNot { it.id == id }.map { e -> if (e.isGroup) e.copy(items = e.items!!.filterNot { it.id == id }) else e },
    ).normal()

    /** [id] at the end of [group] (null or an unknown one — of the menu, before «Настройки»). One already there moves, with its name. */
    fun add(id: String, group: String? = null): MenuLayout {
        if (id == MenuFn.SETTINGS || MenuFn.of(id) == null || groups.any { it.id == id }) return this
        val line = entry(id) ?: MenuEntry(id)
        // Not through remove(): the line may be the last one of the very group it goes to.
        val rest = entries.filterNot { it.id == id }.map { e -> if (e.isGroup) e.copy(items = e.items!!.filterNot { it.id == id }) else e }
        val into = rest.firstOrNull { it.isGroup && it.id == group }
        return MenuLayout(if (into == null) rest + line else rest.map { if (it === into) it.copy(items = it.items!! + line) else it }).normal()
    }

    /** A new group with [id] as its first line. */
    fun addToNewGroup(id: String, name: String): MenuLayout {
        val n = (1..99).first { i -> entries.none { it.id == "$OWN$i" } }
        return MenuLayout(entries + MenuEntry("$OWN$n", clean(name), emptyList())).add(id, "$OWN$n")
    }

    /** One step up (-1) or down (1) among its neighbours. */
    fun move(id: String, by: Int): MenuLayout {
        fun List<MenuEntry>.moved(): List<MenuEntry> {
            val i = indexOfFirst { it.id == id }
            val to = i + by
            if (i < 0 || to !in indices) return this
            return toMutableList().apply { add(to, removeAt(i)) }
        }
        if (id == MenuFn.SETTINGS) return this
        val g = groupOf(id)
        return MenuLayout(if (g == null) entries.moved() else entries.map { if (it === g) it.copy(items = it.items!!.moved()) else it }).normal()
    }

    /** Blank — the usual title back. */
    fun rename(id: String, name: String): MenuLayout {
        if (id == MenuFn.SETTINGS) return this
        val n = clean(name)
        fun MenuEntry.named() = if (this.id == id) copy(name = n) else this
        return MenuLayout(entries.map { e -> e.named().let { if (it.isGroup) it.copy(items = it.items!!.map { i -> i.named() }) else it } })
    }

    /** What «Нет в меню» lists: the functions of this device that the menu does not have. */
    fun missing(phone: Boolean): List<MenuFn> = ids.toSet().let { have -> MenuFn.all(phone).filter { it.id !in have } }
    fun missingReference(): List<MenuFn> = ids.toSet().let { have -> MenuFn.REFERENCE.filter { it.id !in have } }

    private fun normal() = MenuLayout(
        entries.filterNot { it.id == MenuFn.SETTINGS || (it.isGroup && it.items!!.isEmpty()) } + MenuEntry(MenuFn.SETTINGS),
    )

    /** One line each: "id⇥name", the lines of a group start with a tab, a group's id with "#". */
    fun encode(): String = entries.joinToString("\n") { e ->
        if (e.isGroup) "#${e.id}\t${e.name}" + e.items!!.joinToString("") { "\n\t${it.id}\t${it.name}" } else "${e.id}\t${e.name}"
    }

    companion object {
        const val OWN = "own"
        const val NAME_MAX = 30

        private fun clean(s: String) = s.replace(Regex("\\s+"), " ").trim().take(NAME_MAX)

        fun groupTitle(id: String): String = when (id) {
            "air" -> tr("Эфир")
            "exchange" -> tr("Журнал и обмен")
            "help" -> tr("Помощь")
            else -> tr("Группа")
        }

        /** Null for an empty or unreadable text: the usual menu. Functions this version does not know are left out, doubles too. */
        fun decode(text: String): MenuLayout? {
            if (text.isBlank()) return null
            val seen = mutableSetOf<String>()
            val out = mutableListOf<MenuEntry>()
            text.lines().filter { it.isNotBlank() }.forEach { l ->
                val inside = l.startsWith("\t")
                val id = l.trimStart('\t').substringBefore('\t').trim()
                val name = clean(l.trimStart('\t').substringAfter('\t', ""))
                when {
                    id.startsWith("#") -> if (seen.add(id)) out += MenuEntry(id.drop(1), name, emptyList())
                    MenuFn.of(id) == null || !seen.add(id) -> {}
                    inside && out.lastOrNull()?.isGroup == true -> out[out.lastIndex] = out.last().let { it.copy(items = it.items!! + MenuEntry(id, name)) }
                    else -> out += MenuEntry(id, name)
                }
            }
            return MenuLayout(out).normal()
        }

        private fun group(id: String, vararg items: String) = MenuEntry(id, items = items.map { MenuEntry(it) })
        private fun of(vararg e: Any) = MenuLayout(e.map { it as? MenuEntry ?: MenuEntry(it as String) }).normal()

        /** The menu nobody has changed: where the setup starts from and what «Как было» returns to. */
        fun usual(phone: Boolean, simple: Boolean): MenuLayout = when {
            !phone -> of("dashboard", "map", "dx", "history", "transfer", "sheet", "wifi", "features", "reference", "contest", "keys")
            simple -> of("transfer", "sheet", group("help", "features", "reference", "donate"), "rig")
            else -> of(
                "contest", group("air", "rig", "propagation", "satellites", "ft8", "remote"),
                group("exchange", "transfer", "sheet", "wifi", "awards", "history"), group("help", "features", "reference", "donate"),
            )
        }
    }
}

/** The bottom line's own buttons: functions by id. On the phone «Журнал» comes first by itself and counts as one of the six. */
object MenuButtons {
    const val MAX = 6
    val PHONE = listOf("dx", "map", "dashboard")

    fun max(phone: Boolean) = if (phone) MAX - 1 else MAX

    fun decode(text: String?, phone: Boolean): List<String> =
        if (text == null) if (phone) PHONE else emptyList()
        else text.split(',').filter { MenuFn.buttonOk(it) && (!phone || !it.startsWith(MenuFn.CMD)) }.distinct().take(max(phone))

    fun encode(ids: List<String>) = ids.joinToString(",")

    /** [id] instead of the button [at]; past the last one it is added. One already there changes places with it. */
    fun put(ids: List<String>, at: Int, id: String, phone: Boolean): List<String> {
        if (!MenuFn.buttonOk(id)) return ids
        val was = ids.indexOf(id)
        return when {
            was >= 0 && at in ids.indices -> ids.toMutableList().also { it[was] = ids[at]; it[at] = id }
            was >= 0 -> ids
            at in ids.indices -> ids.toMutableList().also { it[at] = id }
            ids.size < max(phone) -> ids + id
            else -> ids
        }
    }
}

/**
 * "Новое в этой версии": new functions and table columns are offered once, with what they do and where to put them. Only to
 * those whose menu would not show them by itself: arranged by hand or «Простой интерфейс». In the full menu nobody has
 * changed a new function simply appears. Closing the window without an answer asks once more at the next start.
 *
 * The state is a word in the settings: "38" — all of 3.8 answered, "38?" — closed once without an answer, blank — before 3.8.
 * 39 stands for 3.8.4.
 */
object MenuOffer {
    const val NOW = 39

    fun functions(phone: Boolean, layout: MenuLayout?, simple: Boolean, state: String, all: List<MenuFn> = MenuFn.all(phone)): List<MenuFn> {
        if (layout == null && !simple) return emptyList()
        val have = (layout ?: MenuLayout.usual(phone, simple)).ids
        return all.filter { it.since > answered(state) && it.id !in have }
    }

    /** New columns of the computer's table are off by default: everybody who updated hears of them. */
    fun due(state: String) = answered(state) < NOW

    fun answered(state: String): Int = state.removeSuffix("?").toIntOrNull()?.let { if (state.endsWith("?")) it - 1 else it } ?: 37
    fun closed(state: String): String = if (state == "$NOW?") "$NOW" else "$NOW?"
    val DONE = "$NOW"
}

/** Where «Настройка меню» opens. */
enum class MenuSetupAt { TOP, MISSING }
