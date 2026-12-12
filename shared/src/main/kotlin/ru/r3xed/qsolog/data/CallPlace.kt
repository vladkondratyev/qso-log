package ru.r3xed.qsolog.data

import ru.r3xed.qsolog.tr
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

/**
 * Where a station is, from its callsign alone, without the internet: the country of cty.dat, and for Russia the region
 * of the callsign. Always approximate: the region's main city or the middle of the country (or of its call area).
 */
data class CallPlace(val country: String, val region: String?, val position: LatLon, val cqZone: String, val ituZone: String, private val utcOffset: Double, private val summer: ZoneId?) {
    /** The country, with the region for Russia. */
    val title: String get() = if (region != null) tr("Россия") + ", " + tr(region) else country

    /** Minutes from UTC at [now], with summer time where the country has it. */
    fun offsetMinutes(now: Long): Int =
        (utcOffset * 60).toInt() + if (summer?.rules?.isDaylightSavings(Instant.ofEpochMilli(now)) == true) 60 else 0

    fun localTime(now: Long): java.time.LocalTime =
        Instant.ofEpochMilli(now).atOffset(ZoneOffset.ofTotalSeconds(offsetMinutes(now) * 60)).toLocalTime()

    private class Spot(val lat: Double, val lon: Double, val utc: Int)

    companion object {
        fun of(call: String): CallPlace? {
            val raw = call.uppercase().trim()
            val hit = Cty.lookup(raw) ?: return null
            val e = hit.entity
            // "R9DEMO/3" and "DL/R9DEMO" are not where the letters say: the region only for a callsign at home.
            val region = RussianRegions.of(raw)?.takeIf { Cty.effective(raw) == raw.substringBefore('/') }
            val spot = region?.let { REGIONS[it.rda] }
            if (region != null && spot != null) return CallPlace(e.name, region.name, LatLon(spot.lat, spot.lon), region.cqZone, region.ituZone, spot.utc.toDouble(), null)
            return CallPlace(e.name, null, LatLon(e.lat, e.lon), hit.cqZone.toString(), hit.ituZone.toString(), e.utcOffset, summer(e))
        }

        private val EUROPE = ZoneId.of("Europe/Berlin")
        private val AMERICA = ZoneId.of("America/New_York")

        /** cty.dat has only winter time: the European Union's summer time and that of the USA and Canada are added. */
        private fun summer(e: Cty.Entity): ZoneId? = when {
            e.prefix == "K" || e.prefix == "VE" || e.prefix == "KL" -> AMERICA
            e.continent == "EU" && e.utcOffset in 0.0..2.0 && e.prefix != "TF" && !e.prefix.startsWith("UA") -> EUROPE
            else -> null
        }

        /** The region's main city and its time (no summer time in Russia), by the RDA letters. */
        private val REGIONS: Map<String, Spot> = """
            KK 56.01 92.87 7;HK 48.48 135.07 10;EA 48.79 132.92 10;SL 46.96 142.73 11;MG 59.56 150.80 11;AM 50.29 127.53 9
            CK 64.73 177.51 12;PK 43.12 131.89 10;BU 51.83 107.58 8;YA 62.03 129.73 9;IR 52.29 104.28 8;ZK 52.03 113.50 9
            HA 53.72 91.44 7;TU 51.72 94.45 7;KT 53.02 158.65 12;SP 59.94 30.31 3;LO 59.57 30.13 3;HE 46.64 32.62 3
            KL 61.79 34.36 3;AR 64.54 40.54 3;NO 67.64 53.01 3;VO 59.22 39.89 3;NV 58.52 31.27 3;PS 57.82 28.33 3
            KO 61.67 50.81 3;MU 68.97 33.08 3;KA 54.71 20.51 2;MA 55.75 37.62 3;MO 55.75 37.62 3;OR 52.97 36.06 3
            LP 52.61 39.60 3;TV 56.86 35.90 3;SM 54.78 32.05 3;YR 57.63 39.87 3;KS 57.77 40.93 3;TL 54.19 37.62 3
            VR 51.66 39.20 3;TB 52.72 41.45 3;RA 54.63 39.74 3;NN 56.33 44.00 3;IV 57.00 40.97 3;VL 56.13 40.41 3
            KU 51.73 36.19 3;KG 54.51 36.26 3;BR 53.24 34.36 3;BO 50.60 36.59 3;VG 48.71 44.51 3;SA 51.53 46.03 4
            PE 53.20 45.00 3;SR 53.20 50.15 4;UL 54.31 48.40 4;KI 58.60 49.67 3;TA 55.79 49.12 3;MR 56.63 47.89 3
            MD 54.18 45.17 3;UD 56.85 53.20 4;CU 56.13 47.25 3;KR 45.04 38.98 3;KC 44.23 42.05 3;ST 45.04 41.97 3
            KM 46.31 44.26 3;SO 43.02 44.68 3;RK 44.95 34.10 3;RO 47.23 39.70 3;DO 48.00 37.80 3;CN 43.32 45.69 3
            IN 43.17 44.81 3;SE 44.61 33.52 3;ZP 47.84 35.14 3;AO 46.35 48.04 4;DA 42.98 47.50 3;KB 43.48 43.61 3
            AD 44.61 40.10 3;LU 48.57 39.31 3;CB 55.16 61.40 5;SV 56.84 60.61 5;PM 58.01 56.25 5;TO 56.48 84.95 7
            HM 61.00 69.02 5;YN 66.53 66.61 5;TN 57.15 65.53 5;OM 54.99 73.37 6;NS 55.03 82.92 7;KN 55.44 65.34 5
            OB 51.77 55.10 5;KE 55.35 86.09 7;BA 54.74 55.97 5;AL 53.35 83.78 7;GA 51.96 85.96 7
        """.split(';', '\n').map { it.trim() }.filter { it.isNotEmpty() }.associate { r ->
            val p = r.split(' ')
            p[0] to Spot(p[1].toDouble(), p[2].toDouble(), p[3].toInt())
        }
    }
}
