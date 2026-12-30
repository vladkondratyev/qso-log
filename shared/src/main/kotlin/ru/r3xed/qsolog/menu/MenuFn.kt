package ru.r3xed.qsolog.menu

import ru.r3xed.qsolog.Donate
import ru.r3xed.qsolog.tr

/**
 * A function of the program that can stand in the ⋮ menu or on a button of the bottom line ("Настройка меню").
 * [id] is kept in the settings: never change it. [ru] and [aboutRu] are Russian texts for tr(); [short] is the label
 * of a button where the title is too long. [since] — the version the function appeared in, 38 = 3.8.
 */
class MenuFn(val id: String, private val ru: String, private val aboutRu: String, private val shortRu: String = "", val on: On = On.BOTH, val since: Int = 37) {
    enum class On { PHONE, COMPUTER, BOTH }

    val title: String get() = if (id == DONATE) Donate.title else if (id == "dashboard" && onComputer) tr("Дашборд") else tr(ru)
    val short: String get() = if (shortRu.isEmpty()) title else tr(shortRu)
    /** One or two sentences: what it does and what it needs. */
    val about: String get() = tr(aboutRu)

    companion object {
        const val SETTINGS = "settings"
        const val DONATE = "donate"
        const val FEATURES = "features"
        const val REF = "ref:"
        /** A command of the computer's «Команды…» without a place in this list: its id starts so. Only for the buttons. */
        const val CMD = "cmd:"

        /** The computer calls the statistics «Дашборд» everywhere; set when it starts. */
        @Volatile var onComputer = false

        private val P = On.PHONE
        private val C = On.COMPUTER

        /** Everything the menu can hold, in the order of the list «Нет в меню». */
        val ALL: List<MenuFn> = listOf(
            MenuFn("contest", "CONTEST MODE", "Карточка для соревнований: номера, обмен, проверка повторов, отчёт ЕРМАК и Cabrillo.", "CONTEST"), // no-tr
            MenuFn("contests", "Справочник контестов", "Список соревнований с датами и правилами: из него включается нужный контест.", "Контесты"), // no-tr
            MenuFn("dashboard", "Статистика", "Сколько связей, стран и диапазонов, графики по дням, часам и видам связи."), // no-tr
            MenuFn("map", "Карта QSO", "Связи и споты на карте мира, отбор по диапазону, виду связи и периоду.", "Карта"), // no-tr
            MenuFn("dx", "DX-кластер", "Кто сейчас работает в эфире. Нажатие на станцию ставит её частоту на трансивер. Нужен интернет.", "Кластер"), // no-tr
            MenuFn("bandmap", "Бендмап", "Станции из кластера на шкале диапазона, рядом с частотой вашего трансивера.", on = C), // no-tr
            MenuFn("rig", "Пульт трансивера", "Частота, диапазон, вид связи и S-метр трансивера на экране. Нужен подключённый CAT.", "Пульт"), // no-tr
            MenuFn("propagation", "Прохождение", "Какие диапазоны открыты днём и ночью, индексы Солнца, вспышки и прогноз магнитных бурь."), // no-tr
            MenuFn("ft8", "FT8 / FT4", "Приём цифровых видов связи без других программ: водопад и станции с отметками по журналу. Нужен звук с трансивера.", "FT8"), // no-tr
            MenuFn("remote", "Удалённая станция", "Слушать трансивер, подключённый к компьютеру, и управлять его частотой с телефона. Нужен QSO-LOG на компьютере в той же сети.", "Станция", on = P), // no-tr
            MenuFn("transfer", "Экспорт и импорт…", "Сохранить журнал в файл ADIF, CSV или отчёт соревнований, загрузить связи из файла.", "Файлы"), // no-tr
            MenuFn("online", "Онлайн-журналы", "Отправить связи в LoTW, eQSL, Club Log, QRZ.com и HAMLOG. Нужна учётная запись на сайте.", "Выгрузка"), // no-tr
            MenuFn("sheet", "Синхронизировать", "Обменяться журналом с вашей Google Таблицей. Нужна таблица, указанная в настройках.", "Таблица"), // no-tr
            MenuFn("wifi", "Синхронизация по Wi-Fi…", "Обмен журналом между телефоном и компьютером в домашней сети, без интернета и облака.", "Wi-Fi"), // no-tr
            MenuFn("backup", "Сделать копию журнала", "Сразу сохраняет копию всего журнала. Из неё журнал можно восстановить в настройках.", "Копия"), // no-tr
            MenuFn("awards", "Дипломы", "Сколько стран, областей и районов сработано и подтверждено и чего ещё не хватает."), // no-tr
            MenuFn("history", "История поиска", "Позывные, которые вы искали, с именем, местом и картой. Записывается, только если вы её включили.", "История"), // no-tr
            MenuFn("station", "Следующая своя станция", "Переключает позывной, локатор и аппаратуру на следующую из «Моих станций».", "Станция →"), // no-tr
            MenuFn("satellites", "Спутники", "Пролёты любительских спутников над вашим QTH, частоты, след на карте и QSO через спутник.", since = 39), // no-tr
            MenuFn("nextrig", "Следующий трансивер", "Переключает CAT и телеграф на следующий из «Моих трансиверов», например с КВ на УКВ.", "Трансивер →", since = 39), // no-tr
            MenuFn("keys", "Клавиши", "Все сочетания клавиш программы по экранам.", on = C), // no-tr
            MenuFn("commands", "Команды…", "Найти любую команду программы по нескольким буквам.", "Команды", on = C), // no-tr
            MenuFn("table", "Журнал таблицей", "Вся история связей таблицей на всё окно или список с карточкой рядом.", "Таблица QSO", on = C), // no-tr
            MenuFn("reference", "Справка и калькуляторы", "Частоты, коды, азбука Морзе, префиксы, расчёт антенн, кабелей и уровней. Работает без интернета.", "Справка"), // no-tr
            MenuFn(FEATURES, "Возможности", "Что умеет программа: описание каждой функции и переход к ней.", since = 38), // no-tr
            MenuFn(DONATE, "Поддержать проект", "Добровольно помочь развитию программы."), // no-tr
            MenuFn(SETTINGS, "Настройки", "Позывной, трансивер, справочники, онлайн-журналы и вид программы."), // no-tr
        )

        /** The tabs of «Справка и калькуляторы», each on its own: a button or a menu line opens the tab at once. */
        val REFERENCE: List<MenuFn> = listOf(
            MenuFn(REF + 0, "Клавиши", "Вкладка справки: сочетания клавиш."), // no-tr
            MenuFn(REF + 1, "Частоты РФ", "Вкладка справки: любительские диапазоны России."), // no-tr
            MenuFn(REF + 2, "План и активность", "Вкладка справки: участки диапазонов по видам связи и частоты активности.", "План"), // no-tr
            MenuFn(REF + 3, "Морзе", "Вкладка справки: азбука Морзе, латиница и кириллица."), // no-tr
            MenuFn(REF + 4, "Фонетический алфавит", "Вкладка справки: как произносить позывной по буквам.", "Алфавит"), // no-tr
            MenuFn(REF + 5, "Коды", "Вкладка справки: Q-код и принятые сокращения."), // no-tr
            MenuFn(REF + 6, "Уровни", "Вкладка справки: пересчёт дБм, ватт и баллов S-метра."), // no-tr
            MenuFn(REF + 7, "Кабели", "Вкладка справки: потери в кабеле."), // no-tr
            MenuFn(REF + 8, "Антенны", "Вкладка справки: размеры простых антенн."), // no-tr
            MenuFn(REF + 9, "Префиксы", "Вкладка справки: страна и зоны по позывному."), // no-tr
            MenuFn(REF + 10, "Прохождение: справка", "Вкладка справки: когда какой диапазон открыт.", "Когда открыто"), // no-tr
        )

        private val BY_ID = (ALL + REFERENCE).associateBy { it.id }
        fun of(id: String): MenuFn? = BY_ID[id]
        fun buttonOk(id: String) = of(id) != null || id.startsWith(CMD)

        fun all(phone: Boolean): List<MenuFn> = ALL.filter { it.on == On.BOTH || (it.on == P) == phone }

        /** The tab of the reference a function opens, null — not one of them. */
        fun referenceTab(id: String): Int? = if (id.startsWith(REF)) id.removePrefix(REF).toIntOrNull() else null
    }
}
