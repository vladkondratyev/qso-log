package ru.r3xed.qsolog

/** "Поддержать проект": the same words and the same page as on qso-log.ru. Only opens the browser; nothing is asked or counted. */
object Donate {
    const val URL = "https://yoomoney.ru/to/4100119698203284"
    val title: String get() = tr("Поддержать проект")
    val text: String get() = tr("Пожертвование полностью добровольное: вы сами решаете, переводить ли деньги и сколько. QSO-LOG остаётся бесплатным для всех, пожертвование не открывает дополнительных функций и не является оплатой программы или услуг.")
    val page: String get() = tr("Откроется страница перевода ЮMoney: там вы указываете сумму и способ оплаты. На своей странице ЮMoney использует cookie.")
}
