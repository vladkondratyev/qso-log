package ru.r3xed.qsolog

/** English texts of 3.6 (see [EN]). */
internal val EN_3_6: Map<String, String> = mapOf(
    "Сегодня: %s QSO" to "Today: %s QSOs",
    "Прохождение загружается…" to "Loading the conditions…",
    "Поиск позывного" to "Find a callsign",
    "Удалённая станция" to
        "Remote station",
    "Слушаю трансивер" to
        "Listening to the transceiver",
    "Адрес компьютера" to
        "The computer's address",
    "Код станции" to
        "Station code",
    "На связи: %s" to
        "Connected: %s",
    "Связь прервалась, подключаюсь снова…" to
        "The connection dropped, connecting again…",
    "Включить звук" to
        "Sound on",
    "Выключить звук" to
        "Sound off",
    "Звук идёт. Частоты нет: на компьютере выключен CAT или трансивер не отвечает." to
        "The sound is on. No frequency: CAT is off on the computer or the transceiver does not answer.",
    "Звук продолжается в карточке связи, в других программах и с выключенным экраном. Передавать отсюда нельзя — только приём." to
        "The sound goes on in the QSO card, in other apps and with the screen off. There is no transmitting from here, receive only.",
    "Слушайте свой трансивер с телефона, пока вы дома. На компьютере откройте Настройки → Оборудование → «Удалённая станция», включите её и перепишите сюда адрес и код." to
        "Listen to your transceiver on the phone while at home. On the computer open Settings → Equipment → “Remote station”, switch it on and copy the address and the code here.",
    "На время прослушивания телефон отключится от трансивера, подключённого к нему самому." to
        "While listening, the phone lets go of the transceiver connected to the phone itself.",
    "Звук и управление трансивером, подключённым к компьютеру с QSO-LOG в той же домашней сети." to
        "The sound and control of the transceiver wired to a computer with QSO-LOG in the same home network.",
    "По этому адресу не удалённая станция QSO-LOG" to
        "There is no QSO-LOG remote station at this address",
    "Удалённая станция работает только в домашней сети" to
        "The remote station works in a home network only",
    "Станция не приняла код. Проверьте его на компьютере; после нескольких ошибок подождите минуту." to
        "The station did not accept the code. Check it on the computer; after several mistakes wait a minute.",
    "Компьютер не отвечает по адресу %s. Он в той же сети Wi-Fi, и «Удалённая станция» на нём включена?" to
        "The computer does not answer at %s. Is it in the same Wi-Fi network, and is “Remote station” on there?",
    "звук пропал" to
        "the sound stopped",
    "нет звукового входа «%s»" to
        "no sound input “%s”",
    "звуковой вход не открывается: занят или нет разрешения на микрофон" to
        "the sound input does not open: it is busy or there is no microphone permission",
    "ждёт телефон" to
        "waiting for the phone",
    "слушают: %s" to
        "listening: %s",
    "Телефон слушает трансивер через этот компьютер" to
        "The phone listens to the transceiver through this computer",
    "Адрес для телефона: %s" to
        "Address for the phone: %s",
    " или " to
        " or ",
    "Код: " to
        "Code: ",
    "Новый код" to
        "New code",
    "Звук трансивера" to
        "The transceiver's sound",
    "Нет звука: %s" to
        "No sound: %s",
    "выберите вход" to
        "choose an input",
    "Выберите вход" to
        "Choose an input",
    "Звуковых входов нет" to
        "No sound inputs",
    "USB — рекомендуется" to
        "USB, recommended",
    "виртуальный кабель — для SDR" to
        "virtual cable, for SDR",
    "микрофон — не для трансивера" to
        "microphone, not for the transceiver",
    "через кабель — сначала прочитайте, как подключить" to
        "by an audio cable: read how to connect it first",
    "Вход не USB. Звук берите только с линейного выхода трансивера (ACC, DATA, LINE OUT), не с динамика и не с наушников." to
        "Not a USB input. Take the sound only from the transceiver's line output (ACC, DATA, LINE OUT), never from the speaker or headphones jack.",
    "Лучше всего USB: у трансиверов с USB вход называется «USB Audio CODEC», у остальных поможет внешняя USB-карта для цифровых видов. Полоска должна двигаться вместе с эфиром и не упираться в край." to
        "USB is best: transceivers with USB show as “USB Audio CODEC”, and for the others there are external USB sound interfaces for digital modes. The bar should move with the air and not hit the end.",
    "Как подключить звук и не перепутать разъёмы" to
        "How to connect the sound and not mix up the jacks",
    "Не перепутайте разъёмы" to
        "Do not mix up the jacks",
    "Можно" to
        "Right",
    "Нельзя" to
        "Never",
    "Как подключить" to
        "How to connect",
    "• Трансивер: линейный выход приёмника — ACC, DATA, LINE OUT, AF OUT. Нужный контакт смотрите в инструкции к трансиверу." to
        "• Transceiver: the receiver's line output: ACC, DATA, LINE OUT, AF OUT. See the transceiver's manual for the pin.",
    "• Компьютер: линейный вход LINE IN, обычно голубое гнездо." to
        "• Computer: the LINE IN jack, usually the blue one.",
    "• Выход на динамик или наушники (EXT SP, SPEAKER, PHONES): напряжение там выше и может сжечь вход звуковой карты, а у некоторых усилителей нельзя соединять провод динамика с массой." to
        "• The speaker or headphones output (EXT SP, SPEAKER, PHONES): its voltage is higher and can burn the sound card's input, and with some amplifiers the speaker wire must not touch the ground.",
    "• Гнездо микрофона MIC (розовое) и общее гнездо гарнитуры на ноутбуке. Если линейного входа нет, возьмите внешнюю USB-карту." to
        "• The MIC jack (pink) and a laptop's combined headset jack. With no line input, use an external USB sound card.",
    "• Контакты передачи и питания в разъёме ACC: MIC, MOD IN, PTT, 13.8 V. Для прослушивания нужны только выход звука и масса." to
        "• The transmit and power pins of the ACC socket: MIC, MOD IN, PTT, 13.8 V. Listening needs only the sound output and the ground.",
    "1. Выключите трансивер и компьютер, отключите антенну." to
        "1. Switch off the transceiver and the computer, disconnect the antenna.",
    "2. Соедините корпуса трансивера и компьютера с заземлением." to
        "2. Connect the cases of the transceiver and the computer to the earth.",
    "3. Подключите кабель, лучше через развязывающий трансформатор 1:1 600 Ом: он разделяет массы и убирает фон." to
        "3. Connect the cable, better through a 1:1 600 ohm isolating transformer: it separates the grounds and removes the hum.",
    "4. Включите всё, поставьте в системе малую громкость входа и прибавляйте, пока полоска не начнёт двигаться с эфиром, не доходя до края." to
        "4. Switch everything on, set a low input volume in the system and raise it until the bar moves with the air without reaching the end.",
    "В грозу отключайте антенну." to
        "Disconnect the antenna in a thunderstorm.",
    "Подключено к линейному выходу" to
        "Connected to the line output",
    "На телефоне: ⋮ → «Удалённая станция», адрес и код отсюда. Телефон слышит приём, видит частоту и S-метр, меняет частоту, диапазон и вид связи (нужен CAT на этом компьютере). Передавать с телефона нельзя. Работает только в домашней сети, звук и команды зашифрованы." to
        "On the phone: ⋮ → “Remote station”, the address and the code from here. The phone hears the receiver, sees the frequency and the S-meter, changes the frequency, band and mode (needs CAT on this computer). It cannot transmit. Works in the home network only; the sound and commands are encrypted.",
    "Отключиться" to
        "Disconnect",
    "звуковой вход не открывается" to
        "the sound input does not open",
    "Удалённая станция только слушает." to
        "The remote station only listens.",
    "Укажите свой позывной в настройках." to
        "Enter your callsign in the settings.",
    "Передачу включает CAT: подключите трансивер к телефону и включите CAT в настройках." to
        "Transmit is keyed by CAT: connect the transceiver to the phone and switch CAT on in the settings.",
    "Нет USB-звука трансивера: звук пошёл бы в динамик телефона." to
        "No USB sound of the transceiver: the tones would go to the phone's speaker.",
    "Сообщение «%s» в FT8 не передать: сложный позывной." to
        "“%s” cannot be sent in FT8: a compound callsign.",
    "Ответа нет, передача остановлена." to
        "No answer, transmitting stopped.",
    "без CAT" to
        "no CAT",
    "Чтобы принимать FT8, телефону нужен звук: с USB-кабеля трансивера или с микрофона рядом с динамиком." to
        "To receive FT8 the phone needs sound: from the transceiver's USB cable or from the microphone near the speaker.",
    "Разрешить микрофон" to
        "Allow the microphone",
    "Звука нет: проверьте кабель или громкость." to
        "No sound: check the cable or the volume.",
    "Звук перегружен: убавьте уровень." to
        "The sound is overloaded: turn it down.",
    "Часы телефона расходятся с эфиром на %s с" to
        "The phone's clock is %s s off the air",
    "Подстроить" to
        "Adjust",
    "Станции появятся в конце каждого периода: FT8 — раз в 15 секунд, FT4 — в 7,5. Трансивер в режиме USB или DATA на частоте FT8." to
        "Stations appear at the end of every period: every 15 seconds in FT8, 7.5 in FT4. The transceiver is in USB or DATA on an FT8 frequency.",
    "В карточку" to
        "To a card",
    "Вызвать" to
        "Call",
    "Дальше: %s" to
        "Next: %s",
    "Передача разрешена" to
        "Transmit allowed",
    "Передача выключена" to
        "Transmit off",
    "Уровень" to
        "Level",
    "Включить передачу?" to
        "Switch transmit on?",
    "Испытательная функция: на разных трансиверах её ещё не проверяли. Начните с малой мощности и на эквиваленте антенны. Телефон сам включает трансивер на передачу по CAT и возвращает на приём; на случай сбоя включите в трансивере ограничение времени передачи (TOT). Уровень звука ставьте такой, чтобы ALC не отклонялся. Передача выключится, когда вы уйдёте с этого экрана." to
        "An experimental function: it has not been tried on different transceivers yet. Start with low power and a dummy load. The phone keys the transceiver over CAT and returns it to receive; in case of a failure switch on the transceiver's time-out timer (TOT). Set the sound level so that ALC does not move. Transmit goes off when you leave this screen.",
    "день · ночь" to
        "day · night",
    "Последний спот" to
        "Last spot",
    "Здесь появится станция, о которой предупредит DX-кластер на телефоне." to
        "The station the phone's DX cluster alerts about will appear here.",
    "%s мин назад" to
        "%s min ago",
    "%s ч назад" to
        "%s h ago",
    "Откройте QSO-LOG на телефоне и включите CAT." to
        "Open QSO-LOG on the phone and switch CAT on.",
    "Телефон не на связи." to
        "The phone is not connected.",
    "диапазон" to
        "band",
    "Назвать позывной" to
        "Say the callsign",
    "вибрация каждые %s мин" to
        "vibrates every %s min",
    "Часы завибрируют, когда пора назвать себя" to
        "The watch vibrates when it is time to identify",
    "минут" to
        "minutes",
    "Пульт" to
        "Remote control",
    "FT8 и FT4 прямо на телефоне (⋮ → FT8 / FT4): водопад, станции каждого периода с отметками по журналу, по нажатию — карточка связи. Передача (ответ, CQ, автоматический обмен, запись в журнал) — испытательная, включается отдельно." to
        "FT8 and FT4 on the phone itself (⋮ → FT8 / FT4): the waterfall, the stations of every period marked against the log, a tap opens a QSO card. Transmit (answer, CQ, automatic exchange, logging) is experimental and is switched on separately.",
    "Удалённая станция (⋮ → «Удалённая станция»): слушайте трансивер, подключённый к домашнему компьютеру, меняйте частоту, диапазон и вид связи с телефона. Только приём и только в домашней сети; звук идёт и с выключенным экраном." to
        "Remote station (⋮ → “Remote station”): listen to the transceiver wired to your home computer and change its frequency, band and mode from the phone. Receive only and in the home network only; the sound goes on with the screen off.",
    "Удалённая станция (Настройки → Оборудование): телефон слушает трансивер через этот компьютер и перестраивает его. Только приём и только в домашней сети, по коду; звук и команды зашифрованы." to
        "Remote station (Settings → Equipment): the phone listens to the transceiver through this computer and tunes it. Receive only, in the home network only, with a code; the sound and commands are encrypted.",
    "Приложение для часов Wear OS (отдельный APK): время UTC, прохождение, последний спот, трансивер, напоминание назвать позывной." to
        "An app for Wear OS watches (a separate APK): UTC time, band conditions, the last spot, the transceiver, a reminder to say your callsign.",
    "Виджет «Эфир» на рабочий стол: время UTC, прохождение по диапазонам, связи за сегодня, кнопка «+ QSO». Долгое нажатие на значок программы: новая связь, DX-кластер, поиск." to
        "A home screen widget: UTC time, conditions by band, today's contacts, a “+ QSO” button. A long press on the app icon: new QSO, DX cluster, search.",
    "Диплом RDA: список районов с 01.01.2026 с названиями, подсказка об упразднённых районах, отметка «новый RDA» в DX-кластере, таблица по диапазонам и файл ADIF для rdaward.ru." to
        "The RDA award: the district list of 01.01.2026 with names, a hint about abolished districts, the “new RDA” mark in the DX cluster, a table by band and an ADIF file for rdaward.ru.",
    "Новое QSO: рядом с цифровым S-метром — шкала. Разделы «Моя станция» и «Прохождение» в новой карточке больше не показываются, они есть в сохранённой связи." to
        "New QSO: a scale beside the S-meter's figures. “My station” and “Propagation” are no longer shown in a new card; a saved contact has them.",
    "Новое QSO: разделы «Моя станция» и «Прохождение» больше не показываются, они есть в сохранённой связи; на планшете рядом с S-метром — шкала." to
        "New QSO: “My station” and “Propagation” are no longer shown, a saved contact has them; on a tablet there is a scale beside the S-meter.",
    "Журнал при первом запуске — таблица с карточкой QSO над ней. Если вы выбирали вид журнала сами, ваш выбор остаётся." to
        "On the first start the log is a table with the QSO card above it. If you have chosen the log's view yourself, your choice stays.",
    "Из обновлений 3.5: карточка QSO в табличном режиме — бланк из ячеек над таблицей с постоянным местом для фото корреспондента: если фото нет, программа поищет его сама, а «Обновить фото» запросит справочники ещё раз; логотип и номер версии — слева над таблицей." to
        "From the updates of 3.5: the QSO card of the table mode is a blank of cells above the table with a permanent place for the station's photo: without one the program looks for it by itself, and “Refresh photo” asks the callbooks again; the logo and the version are above the table at the left.",
    "CAT: если связь с трансивером оборвалась на передаче, программа первым делом возвращает его на приём." to
        "CAT: if the link to the transceiver is lost on transmit, the first thing the program does is return it to receive.",
    "Обновить фото" to "Refresh photo",
        "+ Заметки" to "+ Notes",
        "уходит в ADIF, HAMLOG, QRZ.com, Club Log и eQSL" to "goes to ADIF, HAMLOG, QRZ.com, Club Log and eQSL",
        "уходят в ADIF, QRZ.com, Club Log и eQSL, в HAMLOG — нет" to "go to ADIF, QRZ.com, Club Log and eQSL, not to HAMLOG",
        "Фото не найдено" to "No photo found",
        "Фото не получено" to "Photo not received",
        "Запросить ещё раз" to "Ask again",
        "новый RDA" to "new RDA",
    "Новый RDA: %s" to "New RDA: %s",
    "RDA %s нет в списке районов" to "RDA %s is not in the list of districts",
    "RDA %s отменён, сейчас %s" to "RDA %s is deleted, now %s",
    "RDA %s отменён" to "RDA %s is deleted",
    "RDA %s разделён: %s" to "RDA %s was split: %s",
    "По правилам RDA с 01.01.2026: КВ-диапазоны, подтверждение — бумажная QSL или HQSL из HAMLOG (отметьте в связи «QSL получена»). LoTW и eQSL не засчитываются. Список районов — rdaward.org, от 01.01.2026." to
        "By the RDA rules in force since 01.01.2026: HF bands, confirmed by a paper QSL or an HQSL of HAMLOG (tick “QSL received” in the contact). LoTW and eQSL do not count. The list of districts: rdaward.org, of 01.01.2026.",
    "Сохранить ADIF для RDA" to "Save ADIF for RDA",
    "Район × диапазон × вид" to "District × band × mode",
    "C — телеграф, P — голос, D — цифра; зелёным — подтверждено" to "C — telegraph, P — voice, D — digital; confirmed in green",
    // 3.6.1
    "Сигнал до S9" to "Signal up to S9",
    "Сигнал выше S9" to "Signal over S9",
    "Указатель на шкале" to "Pointer on the scale",
    "Стрелочный: фон шкалы" to "Analog meter: face",
    "Стрелочный: цифры и стрелка" to "Analog meter: figures and needle",
    "Первые два цвета — и у мощности, КСВ и ALC на передаче." to "The first two colours are also those of power, SWR and ALC on transmit.",
    "Вернуть обычные цвета S-метра" to "Back to the usual S-meter colours",
    "Цвета S-метра: Настройки → Интерфейс → «Своя тема» → «S-метр». Свой цвет у сигнала до S9, выше S9 и у указателя; образец меняется сразу." to
        "S-meter colours: Settings → Interface → theme “Custom” → “S-meter”. Your own colour for the signal up to S9, over S9 and for the pointer; the sample changes at once.",
    "Цвета S-метра: Настройки → Интерфейс → «Своя тема» → «S-метр». Свой цвет у сигнала до S9, выше S9 и у указателя, а у стрелочного прибора — ещё фон шкалы, цифры и стрелка; образец меняется сразу." to
        "S-meter colours: Settings → Interface → theme “Custom” → “S-meter”. Your own colour for the signal up to S9, over S9 and for the pointer, and for the analog meter's face, figures and needle; the sample changes at once.",
    "Вид связи в новой карточке: после FT8 в WSJT-X, JTDX или SDR-программе карточка больше не остаётся в FT8, когда трансивер уже переведён на SSB." to
        "Mode in a new card: after FT8 in WSJT-X, JTDX or an SDR program the card no longer stays in FT8 once the radio has been switched to SSB.",
)
