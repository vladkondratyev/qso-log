package ru.r3xed.qsolog

/** English texts of 3.2 (see [EN]): the live CW line, the settings sync fix, the dashboard menu. */
internal val EN_3_2: Map<String, String> = mapOf(
    "живая передача: набранное сразу уходит в эфир" to "live keying: what is typed goes on the air at once",
    "Закрыть живую передачу" to "Close live keying",
    "Живая передача с клавиатуры" to "Live keying from the keyboard",
    "Печатайте — буквы сразу уходят в эфир" to "Type: the letters go on the air at once",
    "Остановить и закрыть" to "Stop and close",
    "Живая передача CW: кнопка с клавиатурой в строке CW карточки (или Alt+K) открывает строку, набранное сразу уходит в эфир на текущей скорости. Переданное бледнеет, Backspace убирает ещё не переданную букву, Esc останавливает передачу и закрывает строку." to
        "Live CW keying: the keyboard button in the card's CW row (or Alt+K) opens a line; what is typed goes on the air at once at the current speed. The sent part fades, Backspace takes back a letter not sent yet, Esc stops the sending and closes the line.",
    "Исправлено закрытие приложения при запуске у тех, кто синхронизирует настройки с компьютером через Google-таблицу." to
        "Fixed: the app closed at start for those who sync the settings with the computer through a Google table.",
    "Пункт «Вид → Дашборд» всегда открывает дашборд (раньше после щелчка по строке журнала он предлагал удалить связь). Ctrl+D в журнале по-прежнему удаляет выбранную строку." to
        "View → Dashboard always opens the dashboard (after a click on a log row it used to offer to delete the contact). Ctrl+D in the log still deletes the chosen row.",
    "С версии 3.1: фото в старой связи, участники соревнования, звёздочка первой связи со страной, переход к дате." to
        "Since 3.1: a photo for an old contact, contest participants, a star on the first contact with a country, go to date.",
)
