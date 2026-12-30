package ru.r3xed.qsolog

import java.net.URLEncoder

/**
 * "Что нового": shown once after an update (not on the first install), and from the settings. Only the newest
 * version's points, in plain words; the full history is on the releases page.
 */
object WhatsNew {
    const val RELEASES_URL = "https://github.com/vladkondratyev/qso-log/releases"

    /** Points of this release, 3.8 to 3.8.4. */
    fun items(desktop: Boolean): List<String> = listOfNotNull(
        if (desktop) null else tr("Исправлено: на Android программа иногда закрывалась с ошибкой, когда её сворачивали при включённом CAT."),
        tr("Спутники: пролёты над вашим QTH на сутки, частоты, след на карте. Кнопка «Новое QSO» сама заполняет спутник и обе частоты."),
        tr("«Мои трансиверы»: у каждого свои модель, порт и скорость, переключение одной кнопкой."),
        if (desktop) tr("Связи из fldigi (RTTY, PSK31, Olivia) сами попадают в журнал. Настройки → «Оборудование и программы».") else null,
        tr("Старые ICOM (IC-736 и другие): скорость 1200 бод и свой адрес CI-V."),
        tr("Кнопкам F1–F8 телеграфа можно дать свои названия."),
        tr("«Меня слышат» и «Прохождение» показывают и приём вашего WSPR."),
        tr("Исправлено: при правке дня или месяца в карточке больше не съезжает год."),
        if (desktop) null else tr("Дату и время в карточке можно выбрать по календарю и на циферблате: долгое нажатие на поле или кнопки под ним."),
        tr("Вид связи, которого нет среди кнопок карточки (SSB, AM, FM и другие), выбирается кнопкой «+» в том же ряду."),
        tr("Новый вид связи DIGITALVOICE — цифровой голос без уточнения. DMR, C4FM и DSTAR уходят в онлайн-журналы как его разновидности, поэтому HAMLOG показывает DIGITALVOICE."),
        if (desktop) null else tr("Исправлено: сертификат LoTW (.p12), сохранённый в TQSL без пароля, загружается."),
        if (desktop) tr("Уведомления о спотах: выбор диапазонов и видов связи, тихие часы.") else tr("Уведомления о спотах: выбор диапазонов и видов связи, тихие часы. Кнопка «На частоту» перестраивает трансивер, в том числе с часов."),
        tr("Громкость трансивера в пульте CAT: ползунок виден, если трансивер сообщает свою громкость."),
        if (desktop) tr("Исправлено: в небольшом окне карточка QSO закрывалась с ошибкой. Теперь журнал уступает ей место.") else null,
        if (desktop) tr("Своё фото корреспондента: если фото не нашлось, нажмите «Из файла».") else tr("Своё фото корреспондента: если фото не нашлось, откройте сохранённую связь и нажмите «Из галереи»."),
        if (desktop) tr("Справочник контестов (соревнования и мини-тесты с турами) теперь есть в меню «Сервис» и в настройках соревнований.") else null,
        tr("Своё меню: уберите из ⋮ лишнее, поменяйте порядок, назовите разделы по-своему. Всё убранное видно в списке «Нет в меню» с пояснениями, вернуть можно в любой момент. Настройки → «Интерфейс»."),
        if (desktop) tr("Свои кнопки в нижней строке окна, до шести: самое нужное в одно нажатие.") else tr("Свои кнопки внизу экрана, до шести: самое нужное под большим пальцем."),
        if (desktop) tr("Новая колонка «Выгрузка» в таблице: буквы L E C Q H показывают, в какие онлайн-журналы уже ушла связь, точка — куда ещё нет.") else null,
        if (desktop) tr("Свои отметки на бендмапе: ввели позывной и ушли с частоты, не записав связь, — станция остаётся на шкале. Щелчок возвращает к ней.") else null,
        tr("Автокопия: вторая копия журнала в вашу папку (флешка, папка облака), предупреждение, если копия не удалась, и восстановление из списка копий."),
        if (desktop) null else tr("Виджет «Эфир»: растяните его, и появятся последние три связи. Нажатие открывает связь."),
        if (desktop) null else tr("Часы Wear OS (отдельный APK 3.8.1): последние связи и запись QSO голосом. Продиктуйте позывной по буквам, проверьте и нажмите «Записать»."),
        tr("Очередь позывных: услышали ещё станцию, пока работаете с первой, — допишите её позывной в то же поле через запятую или пробел (на клавиатуре программы — точкой). После записи связи откроется карточка следующей."),
        if (desktop) null else tr("Связь с трансивером не рвётся, когда программа свёрнута или экран заблокирован. Если трансивер замолчал, программа сама подключается к нему заново."),
        tr("Фото корреспондента в старой связи: кнопка «Найти фото» в карточке. Сначала фото ищется на этом устройстве, в истории поиска и других связях с этой станцией, потом в справочниках."),
        tr("Вся история со станцией: нажмите в карточке на жёлтую плашку «Уже работали», и откроется список всех связей."),
        tr("Пункт «Возможности» в меню: что умеет программа, с описаниями, поиском и переходом к функции."),
        tr("Карта QSO: ряд кнопок над ней настраивается. В «Прохождении» под каждым блоком указан источник, нажатие открывает его сайт."),
        tr("Большой лог из файла ADIF загружается без нехватки памяти."),
        tr("QRZ.ru: вход работает с новой формой сайта. Если вход не удался, имя и город всё равно читаются с открытой страницы."),
        if (desktop) tr("Терминал: qso-log-cli daemon записывает связи из WSJT-X, JTDX и MSHV без открытого окна. На Mac команду qso-log-cli ставит кнопка в настройках.") else null,
        if (desktop) tr("Linux: новый пакет Flatpak для любого дистрибутива.") else null,
    )
}

/** A new GitHub issue with the app's version and the device filled in — no personal data, nothing from the log. */
object ProblemReport {
    /** [crash] — the error the app closed with (see [crashText]): it goes under "Что случилось". */
    fun url(appVersion: String, platform: String, device: String, crash: String? = null): String {
        val body = buildString {
            appendLine("**${tr("Что случилось")}:**")
            if (crash != null) {
                appendLine(tr("Приложение закрылось с ошибкой:"))
                appendLine("```")
                appendLine(crash)
                appendLine("```")
            }
            appendLine()
            appendLine("**${tr("Что ожидали")}:**")
            appendLine()
            appendLine("**${tr("Как повторить")}:**")
            appendLine("1. ")
            appendLine()
            appendLine("---")
            appendLine("QSO-LOG $appVersion · $platform · $device")
        }
        return "https://github.com/vladkondratyev/qso-log/issues/new?body=" + URLEncoder.encode(body, "UTF-8").replace("+", "%20")
    }

    /**
     * The error as text for the report: the exception and its causes with the app's own lines of the stack (and the
     * first lines of each) — short enough for a link. No data of the log: only class names and line numbers.
     */
    fun crashText(t: Throwable): String {
        val sb = StringBuilder()
        var e: Throwable? = t
        var depth = 0
        while (e != null && depth < 4) {
            if (depth > 0) sb.append("Caused by: ")
            sb.append(e.javaClass.name).append(": ").append(e.message.orEmpty().take(200)).append('\n')
            val frames = e.stackTrace
            frames.withIndex().filter { (i, f) -> i < 6 || f.className.startsWith("ru.r3xed") }.take(25).forEach { (_, f) ->
                sb.append("  at ").append(f.className).append('.').append(f.methodName).append('(').append(f.fileName).append(':').append(f.lineNumber).append(")\n")
            }
            e = e.cause?.takeIf { it !== e }
            depth++
        }
        return sb.toString().take(4000).trimEnd()
    }
}
