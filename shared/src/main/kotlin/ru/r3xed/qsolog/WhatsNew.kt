package ru.r3xed.qsolog

import java.net.URLEncoder

/**
 * "Что нового": shown once after an update (not on the first install), and from the settings. Only the newest
 * version's points, in plain words; the full history is on the releases page.
 */
object WhatsNew {
    const val RELEASES_URL = "https://github.com/vladkondratyev/qso-log/releases"

    /** Points of this release, 3.7. */
    fun items(desktop: Boolean): List<String> = listOfNotNull(
        if (desktop) tr("FT8 и FT4 на компьютере (Трансивер → «Приём FT8 / FT4»): водопад, станции каждого периода с отметками по журналу, по кнопке — карточка связи. Только приём. Перед первым включением программа показывает риски подключения к трансиверу.") else null,
        if (desktop) tr("Журнал в терминале: команда qso-log-cli tui показывает таблицу, карточку QSO, DX-кластер и трансивер с теми же сочетаниями клавиш, что в окне. Удобно для Raspberry Pi по SSH.") else null,
        tr("Карта QSO: кнопка «Связи» показывает и убирает связи журнала, рядом отбор по диапазону, виду связи и периоду."),
        tr("Club Log: отправка по новому способу, с личным ключом. Создайте ключ на сайте clublog.org и вставьте его в Настройки → «Справочники и онлайн-журналы». Прежний вход по почте и паролю больше не нужен."),
        if (desktop) null else tr("Меню ⋮ стало коротким: не больше пяти строк, остальное в разделах «Эфир», «Журнал и обмен» и «Помощь». В режиме соревнования остаётся только нужное."),
        if (desktop) null else tr("Поиск и отбор в большом журнале больше не задерживают экран: работа идёт в фоне, журнал не перечитывается на каждую букву."),
        if (desktop) null else tr("Исправлено: при пустом журнале программа зависала и закрывалась при переходе на карту."),
        if (desktop) null else tr("Часы Wear OS (отдельный APK 3.7): с часов можно менять частоту, диапазон и вид связи трансивера."),
        if (desktop) tr("Полный экран: ⌃⌘F на macOS, F11 или Alt+Enter в Windows и Linux.") else null,
        if (desktop) tr("Быстрее и легче: сохранение связи не перечитывает весь журнал, в Windows и Linux программа быстрее запускается, ненужная память возвращается системе.") else null,
        if (desktop) tr("Исправлено: после пропажи COM-порта трансивера программа могла полностью занять одно ядро процессора.") else null,
        if (desktop) tr("Windows: появился установщик. Он ставит программу без прав администратора, добавляет её в меню «Пуск» и обновляет прежнюю версию, журнал не трогает.") else null,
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
