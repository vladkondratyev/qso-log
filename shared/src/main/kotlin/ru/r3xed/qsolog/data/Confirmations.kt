package ru.r3xed.qsolog.data

/**
 * «Подтверждения»: how the log stands with each service — how many contacts went there, how many the other station
 * confirmed, how many still wait. LoTW and eQSL confirm (QSL); QRZ.com, Club Log and HAMLOG only take the log, so for
 * them "sent" is all there is; paper QSL is the card's tick.
 */
object Confirmations {
    data class Line(
        val title: String,
        val sent: Int,
        /** Null: this service gives no confirmations. */
        val confirmed: Int?,
        val log: OnlineLog? = null,
    ) {
        val waiting: Int? get() = confirmed?.let { (sent - it).coerceAtLeast(0) }
    }

    fun lines(log: List<Qso>): List<Line> {
        fun sent(o: OnlineLog) = log.count { o.isSent(it) }
        return listOf(
            Line("LoTW", sent(OnlineLog.LOTW), log.count { OnlineLog.LOTW.isSent(it) && Lotw.isReceived(it.adif) }, OnlineLog.LOTW),
            Line("eQSL", sent(OnlineLog.EQSL), log.count { OnlineLog.EQSL.isSent(it) && Eqsl.isReceived(it.adif) }, OnlineLog.EQSL),
            Line("QRZ.com", sent(OnlineLog.QRZCOM), null, OnlineLog.QRZCOM),
            Line("Club Log", sent(OnlineLog.CLUBLOG), null, OnlineLog.CLUBLOG),
            Line("HAMLOG", sent(OnlineLog.HAMLOG), null, OnlineLog.HAMLOG),
            Line("QSL", log.count { it.qslSent }, log.count { it.qslSent && it.qslRcvd }),
        )
    }
}
