package ru.r3xed.qsolog

import java.net.URLEncoder

/**
 * "Что нового": shown once after an update (not on the first install), and from the settings. Only the newest
 * version's points, in plain words; the full history is on the releases page.
 */
object WhatsNew {
    const val RELEASES_URL = "https://github.com/vladkondratyev/qso-log/releases"

    /**
     * Points of this release: 3.4 — users' wishes of 2026-12-05/06; and what came after the first 3.3 files as their
     * replacements (b3cbe27, 16396bd, 78a6a1e, d1f7e06, 229727f), told here since an update did not show them; the first
     * three — the replacement files of 3.4 (07.12.2026), the next four — of 08.12.2026.
     */
    fun items(desktop: Boolean): List<String> = listOfNotNull(
        // Replacement files of 3.4 (07.12.2026): users' wish and GitHub #17.
        if (desktop) tr("Отдельные окна — по отдельности: «Вид → Отдельное окно: карточка QSO» и «… DX-кластер». У каждого окна свой масштаб: ⌘+ / ⌘− (Ctrl на Windows и Linux) или колёсико с ⌘/Ctrl в самом окне, либо «Вид → Масштаб окон».") else null,
        tr("DX-кластер: время хранения спотов — любое, от 1 минуты до недели (настройки кластера, «Своё время»)."),
        tr("WSJT-X / JTDX: связь, сохранённая и карточкой, и из программы, больше не записывается дважды; повторный вызов только что сработанной станции снова открывает карточку с отметкой повтора."),
        // Replacement files of 3.4 (08.12.2026): users' wishes.
        tr("Позывной в карточке всегда латиницей: буквы, набранные в русской раскладке, становятся латинскими с тех же клавиш (ЙЦУКЕН → QWERTY), точка — «/»."),
        if (desktop) tr("Журнал — списком и таблицей — показывает только что сохранённую связь при любой сортировке, и когда карточка в отдельном окне.") else tr("Журнал показывает только что сохранённую связь при любой сортировке."),
        tr("DX-кластер: несколько серверов сразу (например, обычный кластер и свой CW Skimmer), свои адреса остаются в списке серверов; свежие споты всегда на виду (отключается в настройках кластера)."),
        tr("Максимальный контраст (настройки, рядом с выбором темы): чистый чёрный на белом или белый на чёрном, без серых подписей, чёткие рамки."),
        if (desktop) tr("Работа в терминале без окна: QSO-LOG --cli help (в Windows — qso-log-cli.bat, в Linux — qso-log-cli). Записать связь, найти позывной, справочники, импорт и экспорт ADIF/CSV, статистика, копия журнала, частота трансивера; режим службы — CAT, сервер для JTDX/WSJT-X, мост к SDR и споты кластера.") else null,
        if (desktop) tr("Версия для Raspberry Pi и других компьютеров ARM с 64-битным Linux (пакет linux-arm64.deb).") else null,
        if (desktop) tr("SDR-панорама по TCI (Настройки → CAT): трансивер на CAT и SDR (SDRoxide и др.) на одной частоте и виде в обе стороны — ручка трансивера двигает панораму, щелчок по водопаду перестраивает трансивер. Частота с трансивера Kenwood теперь приходит в SDR без рывков.") else null,
        tr("DX-кластер: кнопка «По частоте» — споты по частоте вместо порядка прихода; выбор запоминается."),
        if (desktop) tr("Окна: открытые DX-кластер и бендмап открываются снова при следующем запуске; размер окна карточки запоминается и у самого маленького окна. Новое окно «Бендмап» (меню «Сервис»): диапазон шкалой, споты на своих частотах, линия трансивера.") else null,
        tr("TCI не отключается от SDR, которые молчат, пока не крутят ручку (SDRoxide)."),
        tr("«Простой интерфейс» (Настройки → Интерфейс): в меню только повседневное, остальное появляется, когда функция используется. Пустой журнал предлагает «Новая связь», «Загрузить старый лог» и «Принять журнал по Wi-Fi»; в дашборде — «Первые шаги» для новых журналов."),
        tr("Настройки разложены по разделам: Станция, Работа в эфире, Журнал и программа, Подключения. Убраны «Подтверждения QSO» и «Дозаполнить»."),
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
