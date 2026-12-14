package ru.r3xed.qsolog

/** English texts of the Wi-Fi sync (see [EN]). */
internal val EN_WIFI_SYNC: Map<String, String> = mapOf(
    "В двух словах" to
        "In short",
    "Ваши телефон и компьютер обмениваются связями напрямую, внутри домашней сети. Интернет, Google и чужие серверы не участвуют." to
        "Your phone and computer exchange contacts directly, inside your home network. No internet, no Google, no one else's servers.",
    "Обмен идёт, пока QSO-LOG открыт на обоих устройствах: через несколько секунд после новой связи и раз в 5 минут. На телефоне свёрнутая программа не обменивается и закрывает порт." to
        "The exchange runs while QSO-LOG is open on both devices: a few seconds after a new contact and every 5 minutes. On a phone, an app in the background does not exchange and closes its port.",
    "Как добавить устройство" to
        "How to add a device",
    "1. На обоих устройствах откройте это окно и ответьте, что сеть ваша." to
        "1. Open this window on both devices and confirm that the network is yours.",
    "2. На одном нажмите «Добавить: показать адрес», на другом — «Добавить: ввести адрес» и наберите его." to
        "2. On one press «Add: show the address», on the other «Add: type the address», and type it there.",
    "3. На обоих экранах появится код из 6 цифр. Сравните: если одинаковый, нажмите «Коды совпадают» на обоих. Если разный, нажмите «Нет»: в сети может быть кто-то посторонний." to
        "3. Both screens show a 6-digit code. Compare them: if they are the same, press «The codes match» on both. If they differ, press «No»: a stranger may be in the network.",
    "Это делается один раз. Дальше устройства узнают друг друга по ключам, которые хранятся только на них." to
        "This is done once. From then on the devices know each other by keys that are kept only on them.",
    "Какой доступ вы даёте" to
        "What access you give",
    "Добавленное устройство может читать, добавлять, менять и удалять связи в этом журнале. Доступ можно ограничить: только получать или только отправлять." to
        "An added device can read, add, change and delete contacts in this log. You can limit the access: only receive or only send.",
    "Пароли, настройки, голосовые заметки и управление трансивером через эту синхронизацию недоступны." to
        "Passwords, settings, voice notes and control of the transceiver are out of reach through this sync.",
    "Гости вашей сети и те, кто знает пароль Wi-Fi, адрес и порт, журнал не получат: нужен ключ добавленного устройства." to
        "Guests of your network and those who know the Wi-Fi password, the address and the port do not get the log: the key of an added device is needed.",
    "Адреса, порт и протоколы" to
        "Addresses, port and protocols",
    "TCP, порт %s — сам обмен. Он зашифрован (TLS). Порт открыт только на адресе этого устройства в домашней сети и только когда нужен." to
        "TCP, port %s: the exchange itself, encrypted (TLS). The port is open only on this device's address in the home network and only when needed.",
    "UDP, порт %s — короткий сигнал «я здесь». В нём нет позывного, имени и связей; понять его могут только ваши устройства." to
        "UDP, port %s: a short «I am here» signal. It holds no callsign, name or contacts; only your devices can understand it.",
    "Принимаются только адреса вашей сети. Подключения из интернета отклоняются, настройки роутера программа не меняет." to
        "Only addresses of your network are accepted. Connections from the internet are refused, and the app does not change the router's settings.",
    "Как устройства находят друг друга" to
        "How the devices find each other",
    "Сеть не сканируется: программа не перебирает адреса и не проверяет чужие порты." to
        "The network is not scanned: the app does not try addresses one by one and does not probe others' ports.",
    "Сначала она обращается по последнему известному адресу. Если там никого нет, отправляет один общий сигнал, не чаще раза в 5 минут. Отвечают на него только ваши устройства." to
        "First it calls the last known address. If nobody is there, it sends one common signal, at most once in 5 minutes. Only your devices answer it.",
    "Сигнал можно выключить. Тогда после смены адресов устройство, возможно, придётся добавить заново." to
        "The signal can be switched off. Then, after the addresses change, the device may have to be added again.",
    "Что происходит с журналом" to
        "What happens to the log",
    "Недостающие связи добавляются на оба устройства. Если связь изменили на обоих, остаётся более поздняя правка, поэтому проверьте, что часы на устройствах точные. Одинаковые связи не задваиваются." to
        "Missing contacts are added on both devices. If a contact was changed on both, the later change stays, so make sure the devices' clocks are right. The same contact is not doubled.",
    "Удалённая связь удаляется и на другом устройстве. Если удалений 20 или больше, программа сначала спросит. Полная очистка журнала не передаётся: связи вернутся с другого устройства." to
        "A deleted contact is deleted on the other device too. With 20 deletions or more the app asks first. Clearing the whole log is not passed on: the contacts come back from the other device.",
    "Если настроена Google Таблица, полученные связи уйдут в неё при следующей синхронизации с ней." to
        "If a Google Sheet is set up, the contacts received go to it at its next sync.",
    "Перед первым обменом с новым устройством сохраняется копия журнала (Настройки → «Автокопия журнала»)." to
        "Before the first exchange with a new device a copy of the log is saved (Settings → «Automatic log backup»).",
    "Чужая сеть" to
        "Someone else's network",
    "В новой сети порт закрыт, пока вы не ответите, что она ваша. В кафе, гостинице и на работе отвечайте «Не включать здесь»." to
        "In a new network the port stays closed until you say the network is yours. In a café, a hotel or at work answer «Not here».",
    "Телефон отличает сети только по адресам и может принять чужую сеть с такими же адресами за вашу. Журнал и тогда получат только ваши устройства." to
        "A phone tells networks apart only by their addresses and may take another network with the same addresses for yours. Even then only your devices get the log.",
    "Потеряли телефон или продали компьютер" to
        "A lost phone or a sold computer",
    "Откройте это окно на оставшемся устройстве и нажмите «Отозвать доступ». То, что уже скопировано на потерянное устройство, удалить на расстоянии нельзя." to
        "Open this window on the device you still have and press «Withdraw access». What has already been copied to the lost device cannot be deleted from afar.",
    "Если не соединяется" to
        "If it does not connect",
    "Оба устройства — в одной сети, не в гостевой: она обычно не пускает устройства друг к другу. VPN на время добавления лучше выключить." to
        "Both devices must be in one network, not the guest one: that usually keeps devices apart. Better switch a VPN off while adding.",
    "Windows спросит о брандмауэре: разрешите только для частных сетей. macOS спросит о доступе к локальной сети: разрешите." to
        "Windows asks about the firewall: allow private networks only. macOS asks about access to the local network: allow it.",
    "QSO-LOG на обоих устройствах — с этой новой синхронизацией. Со старым обменом по Wi-Fi она не соединяется." to
        "QSO-LOG on both devices must have this new sync. It does not connect to the old Wi-Fi exchange.",
    "не добавлено: вы ответили «Нет»" to
        "not added: you answered «No»",
    "Устройство не добавлено. Если коды были разными, проверьте адрес и сеть и попробуйте ещё раз." to
        "The device was not added. If the codes differed, check the address and the network and try again.",
    "На другом устройстве ответили «Нет»: оно не добавлено." to
        "The answer on the other device was «No»: it was not added.",
    "добавлено в «Мои устройства»" to
        "added to «My devices»",
    "Порт %s занят другой программой: укажите другой" to
        "Port %s is taken by another program: set another one",
    "отклонено: адрес не из вашей сети" to
        "refused: the address is not from your network",
    "отклонено: не QSO-LOG или старая версия программы" to
        "refused: not QSO-LOG or an old version of it",
    "отклонено: добавление устройств закрыто" to
        "refused: adding devices is closed",
    "отклонено: нет в списке «Мои устройства»" to
        "refused: not in the list «My devices»",
    "Нет домашней сети: подключитесь к Wi-Fi" to
        "No home network: connect to Wi-Fi",
    "Сначала разрешите синхронизацию в этой сети" to
        "First allow the sync in this network",
    "Адрес %s не из вашей сети (%s). Оба устройства должны быть в одной сети." to
        "The address %s is not from your network (%s). Both devices must be in one network.",
    "Нет соединения с %s:%s. На другом устройстве QSO-LOG открыт, синхронизация включена?" to
        "No connection to %s:%s. Is QSO-LOG open on the other device, and its sync on?",
    "По адресу %s старая версия QSO-LOG или другая программа. Обновите QSO-LOG на обоих устройствах." to
        "At %s there is an old version of QSO-LOG or another program. Update QSO-LOG on both devices.",
    "Устройство пока не найдено в этой сети" to
        "The device has not been found in this network yet",
    "По адресу %s теперь другое устройство" to
        "Another device is at %s now",
    "журналы одинаковые" to
        "the logs are the same",
    "отправлено %s, получено %s, удалено %s" to
        "sent %s, received %s, deleted %s",
    "просит удалить %s связей: ждёт вашего ответа" to
        "asks to delete %s contacts: waits for your answer",
    "Другое устройство не знает это: доступ там отозван. Добавьте устройство заново." to
        "The other device does not know this one: the access was withdrawn there. Add the device again.",
    "На другом устройстве не нажато «Добавить устройство»" to
        "«Add: show the address» is not pressed on the other device",
    "Другое устройство занято обменом, повторите через минуту" to
        "The other device is busy with an exchange, try again in a minute",
    "Версии QSO-LOG разные: обновите программу на обоих устройствах" to
        "The versions of QSO-LOG differ: update the app on both devices",
    "Другое устройство отказало" to
        "The other device refused",
    "Другое устройство не ответило вовремя" to
        "The other device did not answer in time",
    "Соединение прервалось" to
        "The connection broke",
    "Устройство без имени" to
        "A device without a name",
    "Синхронизация по Wi-Fi…" to
        "Wi-Fi sync…",
    "Компьютер" to
        "Computer",
    "Телефон" to
        "Phone",
    "«%s» просит удалить связей: %s. Ответьте в «Синхронизация по Wi-Fi»" to
        "«%s» asks to delete contacts: %s. Answer in «Wi-Fi sync»",
    "Синхронизация по Wi-Fi, без Google" to
        "Wi-Fi sync, without Google",
    "Ваши телефон и компьютер обмениваются связями сами, пока они в одной домашней сети. Доступ получают только устройства, которые вы добавили." to
        "Your phone and computer exchange contacts on their own while they are in one home network. Only the devices you added get access.",
    "Это ваше устройство?" to
        "Is this your device?",
    "Добавить устройство" to
        "Add a device",
    "Синхронизация по Wi-Fi" to
        "Wi-Fi sync",
    "Отозвать доступ у «%s»?" to
        "Withdraw access from «%s»?",
    "Это устройство больше не сможет обмениваться с журналом. Связи на обоих устройствах останутся. Вернуть доступ можно, добавив его заново." to
        "This device will no longer exchange with the log. The contacts stay on both devices. To give the access back, add the device again.",
    "Отозвать доступ" to
        "Withdraw access",
    "Журналы ваших устройств обмениваются напрямую, пока они в одной сети. Без интернета и Google." to
        "Your devices' logs exchange directly while they are in one network. No internet, no Google.",
    "Обмениваться автоматически" to
        "Exchange automatically",
    "Нет домашней сети: подключитесь к Wi-Fi или кабелем к роутеру" to
        "No home network: connect to Wi-Fi or to the router by cable",
    "Это ваша сеть?" to
        "Is this your network?",
    "Вы запретили синхронизацию в этой сети. Порт закрыт." to
        "You refused the sync in this network. The port is closed.",
    "Порт закрыт. Разрешайте только свою домашнюю сеть, а не сеть кафе, гостиницы или работы." to
        "The port is closed. Allow only your home network, not that of a café, a hotel or your work.",
    "Это моя сеть" to
        "It is my network",
    "Один раз" to
        "Just once",
    "Не включать здесь" to
        "Not here",
    "Мои устройства" to
        "My devices",
    "Пока ни одного. Добавьте второе устройство: откройте это окно на обоих." to
        "None yet. Add the second device: open this window on both.",
    "Обменяться сейчас" to
        "Exchange now",
    "Добавить: показать адрес" to
        "Add: show the address",
    "Добавить: ввести адрес" to
        "Add: type the address",
    "Что сейчас открыто" to
        "What is open now",
    "Адрес и порт" to
        "Address and port",
    "порт закрыт" to
        "the port is closed",
    "Протоколы" to
        "Protocols",
    "TCP %s — обмен, зашифрован (TLS)" to
        "TCP %s: the exchange, encrypted (TLS)",
    "UDP %s — сигнал «я здесь»" to
        "UDP %s: the «I am here» signal",
    "UDP — выключен" to
        "UDP: off",
    "Поиск устройств" to
        "Finding devices",
    "Сеть не сканируется: последний известный адрес, затем один общий сигнал" to
        "The network is not scanned: the last known address, then one common signal",
    "Кто может войти" to
        "Who is let in",
    "Никто: нет добавленных устройств" to
        "Nobody: no devices added",
    "Только «Мои устройства», по их ключам" to
        "Only «My devices», by their keys",
    "Что передаётся" to
        "What is sent",
    "Связи и отметки об удалении. Не передаются пароли, настройки и голосовые заметки" to
        "Contacts and deletions. Not sent: passwords, settings and voice notes",
    "Из интернета" to
        "From the internet",
    "Отклоняется всё, что не из сети %s" to
        "Everything not from the network %s is refused",
    "У этого устройства несколько сетей. Синхронизация работает только в выбранной:" to
        "This device has several networks. The sync works only in the chosen one:",
    "Порт и сигнал" to
        "Port and signal",
    "Сменить" to
        "Change",
    "Менять нужно, только если порт занят другой программой. Обычно 7373 на обоих устройствах." to
        "Change it only if another program has taken the port. Usually 7373 on both devices.",
    "Сигнал «я здесь», если адрес сменился" to
        "The «I am here» signal when an address has changed",
    "Кто подключался" to
        "Who has connected",
    "С запуска программы никто" to
        "Nobody since the app started",
    "Неизвестное устройство" to
        "An unknown device",
    "Как это работает" to
        "How it works",
    "Последний обмен: %s" to
        "Last exchange: %s",
    "«%s» просит удалить связей: %s" to
        "«%s» asks to delete contacts: %s",
    "Здесь они пока не удалены. Если вы их не удаляли, оставьте: они вернутся и на другое устройство." to
        "They are not deleted here yet. If you did not delete them, keep them: they will come back on the other device too.",
    "Оставить мои" to
        "Keep mine",
    "Удалить и здесь" to
        "Delete here too",
    "В обе стороны" to
        "Both ways",
    "Только получать сюда" to
        "Only receive here",
    "Только отправлять отсюда" to
        "Only send from here",
    "На другом устройстве откройте это же окно и нажмите «Добавить: показать адрес». Введите адрес с его экрана:" to
        "On the other device open this same window and press «Add: show the address». Type the address from its screen:",
    "Соединиться" to
        "Connect",
    "Программа обратится только по этому адресу: сеть она не сканирует." to
        "The app calls only this address: it does not scan the network.",
    "На другом устройстве: ⋮ → «Синхронизация по Wi-Fi» → «Добавить: ввести адрес». Введите там:" to
        "On the other device: ⋮ → «Wi-Fi sync» → «Add: type the address». Type there:",
    "Жду одно устройство, до 10 минут…" to
        "Waiting for one device, up to 10 minutes…",
    "Журнал откроется, только когда вы сравните код и разрешите доступ." to
        "The log opens only after you compare the code and allow access.",
    "Соединяюсь…" to
        "Connecting…",
    "Сравните код с экраном другого устройства. Если цифры разные, нажмите «Нет»: между устройствами кто-то посторонний." to
        "Compare the code with the other device's screen. If the digits differ, press «No»: a stranger is between the devices.",
    "Теперь подтвердите на другом устройстве…" to
        "Now confirm on the other device…",
    "После подтверждения это устройство сможет читать, добавлять, менять и удалять связи в журнале. Доступ можно отозвать в любой момент." to
        "Once confirmed, this device can read, add, change and delete contacts in the log. You can withdraw the access at any time.",
    "Коды совпадают" to
        "The codes match",
    "«%s» добавлено. Первый обмен начнётся сам." to
        "«%s» is added. The first exchange starts on its own.",
    "Включите на обоих устройствах. Без этого обмен идёт, только пока это окно открыто на обоих, по кнопке «Обменяться сейчас»." to
        "Switch it on on both devices. Without it the exchange runs only while this window is open on both, by the button «Exchange now».",
    "Синхронизация журналов по Wi-Fi: добавьте своё устройство один раз, и телефон с компьютером обмениваются связями сами, пока они в одной домашней сети. Обмен зашифрован, сеть не сканируется; в окне видно, какой адрес и порт открыты и кому дан доступ. С прежними версиями не соединяется: обновите оба устройства." to
        "Log sync over Wi-Fi: add your device once, and the phone and the computer exchange contacts on their own while they are in one home network. The exchange is encrypted and the network is not scanned; the window shows which address and port are open and who has access. It does not connect to earlier versions: update both devices.",
)
