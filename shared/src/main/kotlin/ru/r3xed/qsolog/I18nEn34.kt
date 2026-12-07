package ru.r3xed.qsolog

/** English texts of 3.4 (see [EN]). */
internal val EN_3_4: Map<String, String> = mapOf(
    "По частоте" to "By frequency",
    "НОВАЯ СТРАНА" to "NEW COUNTRY",
    "Работа в терминале без окна: QSO-LOG --cli help (в Windows — qso-log-cli.bat, в Linux — qso-log-cli). Записать связь, найти позывной, справочники, импорт и экспорт ADIF/CSV, статистика, копия журнала, частота трансивера; режим службы — CAT, сервер для JTDX/WSJT-X, мост к SDR и споты кластера." to
        "Working in a terminal without a window: QSO-LOG --cli help (qso-log-cli.bat on Windows, qso-log-cli on Linux). Log a contact, find a callsign, callbooks, ADIF/CSV import and export, statistics, a copy of the log, the transceiver's frequency; a service mode — CAT, the server for JTDX/WSJT-X, the bridge to an SDR and cluster spots.",
    "Версия для Raspberry Pi и других компьютеров ARM с 64-битным Linux (пакет linux-arm64.deb)." to
        "A version for the Raspberry Pi and other ARM computers with 64-bit Linux (the linux-arm64.deb package).",
    "SDR-панорама по TCI (Настройки → CAT): трансивер на CAT и SDR (SDRoxide и др.) на одной частоте и виде в обе стороны — ручка трансивера двигает панораму, щелчок по водопаду перестраивает трансивер. Частота с трансивера Kenwood теперь приходит в SDR без рывков." to
        "SDR panorama over TCI (Settings → CAT): the transceiver on CAT and an SDR (SDRoxide and others) on one frequency and mode both ways — the transceiver's dial moves the panorama, a click on the waterfall tunes the transceiver. A Kenwood's frequency now reaches the SDR without jerks.",
    "DX-кластер: кнопка «По частоте» — споты по частоте вместо порядка прихода; выбор запоминается." to
        "DX cluster: a «By frequency» button — spots by frequency instead of the order they came in; the choice is kept.",
    "Окна: открытые DX-кластер и бендмап открываются снова при следующем запуске; размер окна карточки запоминается и у самого маленького окна. Новое окно «Бендмап» (меню «Сервис»): диапазон шкалой, споты на своих частотах, линия трансивера." to
        "Windows: the DX cluster and the bandmap left open come back at the next start; the card window's size is kept even at its smallest. A new «Bandmap» window (Service menu): the band as a scale, spots at their frequencies, the transceiver's line.",
    "TCI не отключается от SDR, которые молчат, пока не крутят ручку (SDRoxide)." to
        "TCI stays connected to SDRs that keep quiet until the dial turns (SDRoxide).",
    "«Простой интерфейс» (Настройки → Интерфейс): в меню только повседневное, остальное появляется, когда функция используется. Пустой журнал предлагает «Новая связь», «Загрузить старый лог» и «Принять журнал по Wi-Fi»; в дашборде — «Первые шаги» для новых журналов." to
        "«Simple interface» (Settings → Interface): the menus show the everyday items, the rest appears once a feature is used. An empty log offers «New QSO», «Load an old log» and «Receive a log over Wi-Fi»; the dashboard has «First steps» for new logs.",
    "Настройки разложены по разделам: Станция, Работа в эфире, Журнал и программа, Подключения. Убраны «Подтверждения QSO» и «Дозаполнить»." to
        "Settings are grouped: Station, On the air, Log and program, Connections. «QSO confirmations» and «Fill in» are gone.",
    "работа в терминале" to "working in a terminal",
    "Тот же журнал и настройки, что у окна программы; настройки меняются в окне." to "The same log and settings as the program's window; settings are changed in the window.",
    "связи, новые внизу" to "contacts, newest at the bottom",
    "связи с позывным: были ли на этом диапазоне и виде" to "contacts with a callsign: worked on this band and mode or not",
    "записать связь (по умолчанию — данные из справочников)" to "log a contact (filled from the callbooks unless --no-lookup)",
    "справочники: имя, QTH, локатор, страна" to "callbooks: name, QTH, locator, country",
    "добавить связи из файла (повторы пропускаются)" to "add contacts from a file (repeats are skipped)",
    "сохранить журнал (--new — только ещё не выгруженные)" to "save the log (--new — only those not exported yet)",
    "связи, страны, диапазоны, виды" to "contacts, countries, bands, modes",
    "копия журнала в ADIF" to "a copy of the log in ADIF",
    "трансивер по настройкам CAT: частота, вид, S-метр" to "the transceiver by the CAT settings: frequency, mode, S-meter",
    "служба до Ctrl+C: CAT, сервер rigctld для JTDX/WSJT-X," to "a service until Ctrl+C: CAT, the rigctld server for JTDX/WSJT-X,",
    "мост CAT↔TCI, споты кластера (новые страны и диапазоны)" to "the CAT↔TCI bridge, cluster spots (new countries and bands)",
    "Папка данных: %s" to "Data folder: %s",
    "Нет такой команды: %s" to "No such command: %s",
    "Справка: QSO-LOG --cli help" to "Help: QSO-LOG --cli help",
    "Ошибка: %s" to "Error: %s",
    "Неизвестный ключ: %s" to "Unknown option: %s",
    "файл" to "file",
    "%s в журнале нет" to "%s is not in the log",
    "Связей: %s; диапазоны: %s; виды: %s" to "Contacts: %s; bands: %s; modes: %s",
    "В справочниках нет (или учётные записи не указаны в настройках)" to "Not in the callbooks (or no accounts in the settings)",
    "Укажите --band или --freq" to "Give --band or --freq",
    "Время: ГГГГ-ММ-ДД ЧЧ:ММ (UTC), например 2026-12-06 18:30" to "Time: YYYY-MM-DD HH:MM (UTC), e.g. 2026-12-06 18:30",
    "Внимание: повтор — %s уже есть на %s %s в эти 10 минут" to "Note: a repeat — %s is already logged on %s %s within these 10 minutes",
    "Нет файла %s" to "No file %s",
    "Импортировано: %s, повторов пропущено: %s, записей с ошибками: %s" to "Imported: %s, repeats skipped: %s, faulty records: %s",
    "Сохранено связей: %s → %s" to "Contacts saved: %s → %s",
    "Копия: %s связей → %s" to "Copy: %s contacts → %s",
    "Связей: %s" to "Contacts: %s",
    "Позывных: %s" to "Callsigns: %s",
    "Стран (DXCC): %s" to "Countries (DXCC): %s",
    "Первая: %s, последняя: %s" to "First: %s, last: %s",
    "Диапазоны: %s" to "Bands: %s",
    "Виды: %s" to "Modes: %s",
    "CAT выключен в настройках" to "CAT is off in the settings",
    "Трансивер не ответил" to "The transceiver did not answer",
    "CAT выключен в настройках: трансивер не подключается" to "CAT is off in the settings: the transceiver is not connected",
    "CAT: %s — нет ответа" to "CAT: %s — no answer",
    "CAT: %s" to "CAT: %s",
    "CAT: подключаюсь (%s)" to "CAT: connecting (%s)",
    "Мост CAT↔TCI: %s:%s" to "CAT↔TCI bridge: %s:%s",
    "Кластер: %s" to "Cluster: %s",
    "подключён к %s" to "connected to %s",
    "Нечего запускать: CAT выключен, кластер не настроен" to "Nothing to run: CAT is off, the cluster is not set up",
    "Работаю. Остановка — Ctrl+C." to "Running. Stop with Ctrl+C.",
    "Отдельное окно: карточка QSO" to "Separate window: QSO card",
    "Отдельное окно: DX-кластер" to "Separate window: DX cluster",
    "Масштаб окон" to "Window scale",
    "Карточка QSO" to "QSO card",
    "как главное" to "as the main one",
    "Как главное окно (%s)" to "As the main window (%s)",
    "Карточку QSO и DX-кластер можно открывать в своих окнах — по отдельности: например, только кластер на втором мониторе, а карточка на месте. Журнал остаётся в главном окне. У каждого окна свой масштаб: ⌘+ / ⌘− (Ctrl на Windows и Linux) или колёсико с ⌘/Ctrl в этом окне, либо «Вид → Масштаб окон». В кластере кнопка «По трансиверу» показывает споты диапазона и вида, на котором стоит трансивер (CAT)." to
        "The QSO card and the DX cluster can open in windows of their own — each apart: say, only the cluster on the second monitor while the card stays in place. The log stays in the main window. Each window has its own scale: ⌘+ / ⌘− (Ctrl on Windows and Linux) or the wheel with ⌘/Ctrl in that window, or «View → Window scale». In the cluster the «By the radio» button shows the spots of the band and mode the transceiver is on (CAT).",
    "Своё время, минут (1–10080)" to "Own time, minutes (1–10080)",
    "От 1 минуты до недели (10080)" to "From 1 minute to a week (10080)",
    "Отдельные окна — по отдельности: «Вид → Отдельное окно: карточка QSO» и «… DX-кластер». У каждого окна свой масштаб: ⌘+ / ⌘− (Ctrl на Windows и Linux) или колёсико с ⌘/Ctrl в самом окне, либо «Вид → Масштаб окон»." to
        "Separate windows, each on its own: «View → Separate window: QSO card» and «… DX cluster». Each window has its own scale: ⌘+ / ⌘− (Ctrl on Windows and Linux) or the wheel with ⌘/Ctrl in that window, or «View → Window scale».",
    "DX-кластер: время хранения спотов — любое, от 1 минуты до недели (настройки кластера, «Своё время»)." to
        "DX cluster: spots are kept for any time, from 1 minute to a week (cluster settings, «Own time»).",
    "WSJT-X / JTDX: связь, сохранённая и карточкой, и из программы, больше не записывается дважды; повторный вызов только что сработанной станции снова открывает карточку с отметкой повтора." to
        "WSJT-X / JTDX: a contact saved both from the card and by the program is no longer logged twice; calling a station just worked again opens its card anew with the repeat mark.",
)
