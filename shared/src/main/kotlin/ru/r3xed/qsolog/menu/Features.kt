package ru.r3xed.qsolog.menu

import ru.r3xed.qsolog.tr

/** One thing the program can do. [fn] — the function of [MenuFn] a tap opens; null — it works by itself, inside another screen. */
class Feature(val title: String, val about: String, val fn: String? = null)
class FeatureGroup(val title: String, val items: List<Feature>)

/** «Возможности»: everything the program does, in plain words, by sections. The functions bring their own texts. */
object Features {
    fun groups(phone: Boolean): List<FeatureGroup> {
        val here = MenuFn.all(phone).associateBy { it.id }
        fun fn(id: String) = here[id]?.let { Feature(it.title, it.about, id) }
        fun group(title: String, vararg items: Feature?) = FeatureGroup(title, items.filterNotNull())
        return listOf(
            group(
                tr("Журнал и карточка QSO"),
                Feature(tr("Данные по позывному"), tr("Введите позывной — имя, QTH, локатор, страна и расстояние заполнятся сами из QRZ.ru, QRZ.com, HamQTH или QRZCQ. Нужны интернет и учётная запись справочника, она указывается в настройках.")),
                Feature(tr("Повтор и прошлые связи"), tr("Карточка сразу показывает, работали ли вы с этой станцией, когда, на каком диапазоне и каким видом связи.")),
                Feature(tr("Очередь позывных"), tr("Слышите ещё станции? Допишите их в поле позывного через запятую или пробел. После записи связи откроется карточка следующей.")),
                Feature(tr("Голосовая заметка и фото"), tr("К связи можно приложить запись голосом и фото корреспондента. Нет фото в старой связи — нажмите «Найти фото».")),
                Feature(tr("Поиск и фильтры"), tr("Поиск по позывному, имени, QTH и комментарию, отбор по диапазону, виду связи и периоду.")),
                fn("table"), fn("history"), fn("dashboard"), fn("awards"), fn("station"),
            ),
            group(
                tr("Эфир"),
                fn("dx"), fn("bandmap"), fn("map"), fn("propagation"), fn("satellites"), fn("rig"), fn("nextrig"), fn("ft8"), fn("remote"),
                Feature(tr("Частота и вид связи с трансивера"), tr("Подключите трансивер по CAT — частота и вид связи будут попадать в карточку сами. Настройки → «Оборудование и программы».")),
                Feature(tr("WSJT-X, JTDX и MSHV"), tr("Связи из этих программ записываются в журнал сами, по сети. Включается в настройках.")),
            ),
            group(tr("Соревнования"), fn("contest"), fn("contests")),
            group(
                tr("Обмен и копии"),
                fn("transfer"), fn("online"), fn("wifi"), fn("sheet"), fn("backup"),
                Feature(tr("Автокопия"), tr("Журнал сам сохраняется в файл раз в день, неделю или месяц. Вторая копия может уходить в вашу папку, например на флешку.")),
            ),
            group(
                tr("Под себя"),
                Feature(tr("Меню и кнопки"), tr("Уберите из меню лишнее, поменяйте порядок, поставьте свои кнопки внизу. Настройки → «Интерфейс».")),
                Feature(tr("Кнопки карты"), tr("Значок настройки в шапке карты QSO: какие слои показывать в ряду над картой и в каком порядке.")),
                if (phone) Feature(tr("Виджет «Эфир»"), tr("Прохождение и последние связи на главном экране телефона. Добавляется долгим нажатием на свободное место экрана.")) else null,
                if (phone) Feature(tr("Часы Wear OS"), tr("Время UTC, прохождение, частота трансивера и запись QSO голосом. Приложение для часов ставится отдельно.")) else null,
                fn("commands"), fn("keys"),
            ),
            group(tr("Помощь"), fn("reference"), fn(MenuFn.SETTINGS), fn(MenuFn.DONATE)),
        )
    }

    /** Only what has every word of [query] in its title or text; empty sections go away. */
    fun find(groups: List<FeatureGroup>, query: String): List<FeatureGroup> {
        val words = query.lowercase().split(' ').filter { it.isNotBlank() }
        if (words.isEmpty()) return groups
        return groups.map { g -> FeatureGroup(g.title, g.items.filter { f -> words.all { it in (f.title + " " + f.about).lowercase() } }) }.filter { it.items.isNotEmpty() }
    }
}
