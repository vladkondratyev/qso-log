package ru.r3xed.qsolog

import java.net.URLEncoder

/**
 * "Что нового": shown once after an update (not on the first install), and from the settings. Only the newest
 * version's points, in plain words; the full history is on the releases page.
 */
object WhatsNew {
    const val RELEASES_URL = "https://github.com/vladkondratyev/qso-log/releases"

    /** Points of this release: 3.3 — users' list of 2026-12-03, GitHub #15 and #16. */
    fun items(desktop: Boolean): List<String> = listOfNotNull(
        tr("Обмен журналами по Wi-Fi без Google Таблицы: ⋮ → «Обмен по Wi-Fi». Одно устройство показывает адрес и код, другое подключается — журналы объединяются. Если настроена Google Таблица, полученное уходит и в неё."),
        tr("TCI для SDR (ExpertSDR, SunSDR, Thetis): частота, вид, передача и S-метр, телеграф через TCI и споты кластера на панораме."),
        tr("Латиница из справочников (как в загранпаспорте): настройка в «Данных о корреспонденте»."),
        tr("«Подтверждения QSO» в меню ⋮: сколько связей отправлено в LoTW, eQSL и другие сервисы, сколько подтверждено и как это работает."),
        if (desktop) tr("Отдельные окна для карточки QSO и DX-кластера (меню «Вид»); в кластере — споты по диапазону и виду трансивера и кнопка отключения от сервера. Стрелочный S-метр в пульте.") else null,
        tr("Шаг 500 Гц в пульте трансивера; громкость и тон самоконтроля CW — свои, не зависят от системного микшера."),
        tr("Удаление всех выбранных записей больших журналов (десятки тысяч) теперь удаляет все сразу."),
        if (desktop) tr("OmniRig: частота трансиверов, у которых OmniRig даёт только VFO A/B (Yaesu FTX-1 и др.).") else null,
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
