package ru.r3xed.qsolog

import java.net.URLEncoder

/**
 * "Что нового": shown once after an update (not on the first install), and from the settings. Only the newest
 * version's points, in plain words; the full history is on the releases page.
 */
object WhatsNew {
    const val RELEASES_URL = "https://github.com/vladkondratyev/qso-log/releases"

    /** Points of this release: 3.6.1 and all of 3.6 (it was not offered as an update), what came as the replacement files of 3.5 (12.12.2026) and of 3.6 (15.12.2026). */
    fun items(desktop: Boolean): List<String> = listOfNotNull(
        if (desktop) tr("Цвета S-метра: Настройки → Интерфейс → «Своя тема» → «S-метр». Свой цвет у сигнала до S9, выше S9 и у указателя, а у стрелочного прибора — ещё фон шкалы, цифры и стрелка; образец меняется сразу.") else tr("Цвета S-метра: Настройки → Интерфейс → «Своя тема» → «S-метр». Свой цвет у сигнала до S9, выше S9 и у указателя; образец меняется сразу."),
        tr("Вид связи в новой карточке: после FT8 в WSJT-X, JTDX или SDR-программе карточка больше не остаётся в FT8, когда трансивер уже переведён на SSB."),
        if (desktop) null else tr("FT8 и FT4 прямо на телефоне (⋮ → FT8 / FT4): водопад, станции каждого периода с отметками по журналу, по нажатию — карточка связи. Передача (ответ, CQ, автоматический обмен, запись в журнал) — испытательная, включается отдельно."),
        if (desktop) null else tr("Удалённая станция (⋮ → «Удалённая станция»): слушайте трансивер, подключённый к домашнему компьютеру, меняйте частоту, диапазон и вид связи с телефона. Только приём и только в домашней сети; звук идёт и с выключенным экраном."),
        if (desktop) tr("Удалённая станция (Настройки → Оборудование): телефон слушает трансивер через этот компьютер и перестраивает его. Только приём и только в домашней сети, по коду; звук и команды зашифрованы.") else null,
        if (desktop) null else tr("Приложение для часов Wear OS (отдельный APK): время UTC, прохождение, последний спот, трансивер, напоминание назвать позывной."),
        if (desktop) null else tr("Виджет «Эфир» на рабочий стол: время UTC, прохождение по диапазонам, связи за сегодня, кнопка «+ QSO». Долгое нажатие на значок программы: новая связь, DX-кластер, поиск."),
        tr("Синхронизация журналов по Wi-Fi: добавьте своё устройство один раз, и телефон с компьютером обмениваются связями сами, пока они в одной домашней сети. Обмен зашифрован, сеть не сканируется; в окне видно, какой адрес и порт открыты и кому дан доступ. С прежними версиями не соединяется: обновите оба устройства."),
        tr("Диплом RDA: список районов с 01.01.2026 с названиями, подсказка об упразднённых районах, отметка «новый RDA» в DX-кластере, таблица по диапазонам и файл ADIF для rdaward.ru."),
        if (desktop) tr("Новое QSO: рядом с цифровым S-метром — шкала. Разделы «Моя станция» и «Прохождение» в новой карточке больше не показываются, они есть в сохранённой связи.") else null,
        if (desktop) null else tr("Новое QSO: разделы «Моя станция» и «Прохождение» больше не показываются, они есть в сохранённой связи; на планшете рядом с S-метром — шкала."),
        if (desktop) tr("Журнал при первом запуске — таблица с карточкой QSO над ней. Если вы выбирали вид журнала сами, ваш выбор остаётся.") else null,
        if (desktop) tr("Из обновлений 3.5: карточка QSO в табличном режиме — бланк из ячеек над таблицей с постоянным местом для фото корреспондента: если фото нет, программа поищет его сама, а «Обновить фото» запросит справочники ещё раз; логотип и номер версии — слева над таблицей.") else null,
        tr("CAT: если связь с трансивером оборвалась на передаче, программа первым делом возвращает его на приём."),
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
