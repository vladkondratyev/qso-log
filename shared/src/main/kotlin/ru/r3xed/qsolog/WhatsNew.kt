package ru.r3xed.qsolog

import java.net.URLEncoder

/**
 * "Что нового": shown once after an update (not on the first install), and from the settings. Only the newest
 * version's points, in plain words; the full history is on the releases page.
 */
object WhatsNew {
    const val RELEASES_URL = "https://github.com/vladkondratyev/qso-log/releases"

    /**
     * Points of this release: 3.5 — users' wishes of 2026-12-12; after them what came as the replacement files of 3.4
     * (07 and 08.12.2026), told here since an update did not show them to everybody.
     */
    fun items(desktop: Boolean): List<String> = listOfNotNull(
        if (desktop) tr("Журнал таблицей: логотип и номер версии слева вверху, строки компактнее; отступ вокруг текста настраивается от 0 до половины буквы (Настройки → Интерфейс).") else null,
        if (desktop) tr("Карточка QSO в табличном режиме — бланк из ячеек над таблицей: все поля связи сразу на виду, журнал под ним не закрыт; такой же бланк и в отдельном окне. Обычная карточка возвращается переключателем в настройках интерфейса.") else null,
        if (desktop) tr("Новое QSO: страна или область, расстояние, азимут по короткому и длинному пути, зоны CQ и ITU и местное время видны сразу при наборе позывного, без интернета.") else null,
        tr("Только что записанная связь всегда видна в журнале: раньше при сортировке «новые сверху» она могла остаться над видимой частью списка."),
        if (desktop) tr("Меньше нагрузка на компьютер: поиск не перечитывает весь журнал на каждую букву, часы в карточке и опрос трансивера не перерисовывают окно без нужды, сообщения внизу не копятся в очереди.") else null,
        if (desktop) tr("OmniRig и SDR по TCI: частота передаётся быстрее, панорама больше не отскакивает на старую частоту.") else null,
        tr("DX-кластер: кнопка «Одной строкой» — каждый спот в одну строку; расстояние до российских станций считается до центра их области, а не всей Азиатской России."),
        tr("Справка → Морзе: одна таблица вместо двух азбук — латиница с русскими буквами того же сигнала и цифры (основное), отдельно русские буквы со своими сигналами и знаки. Вкладка «Позывные» теперь называется «Фонетический алфавит»."),
        if (desktop) null else tr("«Плотный журнал» перенесён из меню ⋮ в Настройки → Интерфейс."),
        if (desktop) tr("Исправлено: Backspace в поле адреса «Обмен по Wi-Fi» и в других окнах больше не предлагает удалить выделенные связи.") else null,
        tr("Xiegu X6200 / X6100 по Wi-Fi (WFSERVER): подсказка в настройках CAT, что включить в трансивере и какие имя и пароль вписать."),
        // Replacement files of 3.4 (07.12.2026): users' wish and GitHub #17.
        if (desktop) tr("Отдельные окна — по отдельности: «Вид → Отдельное окно: карточка QSO» и «… DX-кластер». У каждого окна свой масштаб: ⌘+ / ⌘− (Ctrl на Windows и Linux) или колёсико с ⌘/Ctrl в самом окне, либо «Вид → Масштаб окон».") else null,
        tr("DX-кластер: время хранения спотов — любое, от 1 минуты до недели (настройки кластера, «Своё время»)."),
        tr("WSJT-X / JTDX: связь, сохранённая и карточкой, и из программы, больше не записывается дважды; повторный вызов только что сработанной станции снова открывает карточку с отметкой повтора."),
        // Replacement files of 3.4 (08.12.2026): users' wishes.
        tr("Позывной в карточке всегда латиницей: буквы, набранные в русской раскладке, становятся латинскими с тех же клавиш (ЙЦУКЕН → QWERTY), точка — «/»."),
        if (desktop) tr("Журнал — списком и таблицей — показывает только что сохранённую связь при любой сортировке, и когда карточка в отдельном окне.") else tr("Журнал показывает только что сохранённую связь при любой сортировке."),
        tr("DX-кластер: несколько серверов сразу (например, обычный кластер и свой CW Skimmer), свои адреса остаются в списке серверов; свежие споты всегда на виду (отключается в настройках кластера)."),
        tr("Максимальный контраст (настройки, рядом с выбором темы): чистый чёрный на белом или белый на чёрном, без серых подписей, чёткие рамки."),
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
