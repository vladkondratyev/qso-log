package ru.r3xed.qsolog.data

import ru.r3xed.qsolog.cat.CatFormat
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.util.zip.GZIPInputStream
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/** Where a satellite is seen from the station: degrees, km; [rangeRate] km/s, negative while it comes nearer. */
data class SatLook(val azimuth: Double, val elevation: Double, val rangeKm: Double, val rangeRate: Double)

/** One pass over the station: from rise to set, the highest point between. */
data class SatPass(
    val sat: Satellite, val rise: Long, val set: Long, val top: Long,
    val riseAz: Double, val topAz: Double, val setAz: Double, val maxEl: Double,
)

/** A transmitter or transponder of a satellite, Hz (SatNOGS DB). [invert]: a linear transponder whose sideband turns over. */
data class SatTransmitter(
    val title: String, val mode: String, val uplink: Long?, val uplinkHigh: Long?, val downlink: Long?, val downlinkHigh: Long?, val invert: Boolean,
    val updated: String = "",
) {
    /** One can be worked through it, not only listened to. */
    val twoWay: Boolean get() = uplink != null && downlink != null
    val voice: Boolean get() = mode.uppercase() in setOf("FM", "FMN", "USB", "LSB", "SSB")
}

/** A satellite with its orbit; [adif] — its name for SAT_NAME: as LoTW lists it, else the OSCAR number or the catalogue's name. */
class Satellite(val elements: SatElements) {
    private val model = Sgp4.of(elements)
    val norad get() = elements.norad
    val computed: Boolean get() = model != null
    val adif: String get() = Satellites.LOTW[norad] ?: Regex("\\(([A-Z]{2}-\\d+)\\)").find(elements.name)?.groupValues?.get(1) ?: elements.name
    /** "SO-50", or as CelesTrak calls it. */
    val title: String get() = if (norad == 25544) "ISS" else adif
    /** One of those people make contacts through. */
    val working: Boolean get() = norad in Satellites.WORKING

    /** Position and velocity turned with the Earth (km, km/s), null when the orbit cannot be computed. */
    private fun earthFixed(ms: Long): DoubleArray? {
        val p = model?.at((ms - elements.epochMs) / 60_000.0) ?: return null
        val g = gmst(ms)
        val c = cos(g); val s = sin(g)
        val x = c * p[0] + s * p[1]
        val y = -s * p[0] + c * p[1]
        return doubleArrayOf(x, y, p[2], c * p[3] + s * p[4] + EARTH_TURN * y, -s * p[3] + c * p[4] - EARTH_TURN * x, p[5])
    }

    fun look(qth: LatLon, ms: Long): SatLook? {
        val p = earthFixed(ms) ?: return null
        val lat = qth.lat * PI / 180; val lon = qth.lon * PI / 180
        val n = A / sqrt(1 - E2 * sin(lat) * sin(lat))
        val dx = p[0] - n * cos(lat) * cos(lon)
        val dy = p[1] - n * cos(lat) * sin(lon)
        val dz = p[2] - n * (1 - E2) * sin(lat)
        val east = -sin(lon) * dx + cos(lon) * dy
        val north = -sin(lat) * cos(lon) * dx - sin(lat) * sin(lon) * dy + cos(lat) * dz
        val up = cos(lat) * cos(lon) * dx + cos(lat) * sin(lon) * dy + sin(lat) * dz
        val range = sqrt(dx * dx + dy * dy + dz * dz)
        return SatLook((atan2(east, north) * 180 / PI).mod(360.0), asin(up / range) * 180 / PI, range, (dx * p[3] + dy * p[4] + dz * p[5]) / range)
    }

    /** The point on the ground right under it. */
    fun under(ms: Long): LatLon? {
        val p = earthFixed(ms) ?: return null
        val r = hypot(p[0], p[1])
        var lat = atan2(p[2], r)
        repeat(4) { lat = atan2(p[2] + E2 * A / sqrt(1 - E2 * sin(lat) * sin(lat)) * sin(lat), r) }
        return LatLon(lat * 180 / PI, atan2(p[1], p[0]) * 180 / PI)
    }

    /** The passes over [qth] that end after [from] and rise before [until], no lower than [minEl] at the top. */
    fun passes(qth: LatLon, from: Long, until: Long, minEl: Double = 0.0): List<SatPass> {
        if (!computed) return emptyList()
        fun el(t: Long) = look(qth, t)?.elevation ?: -90.0
        /** The moment between [a] (below, or above when not [up]) and [b] when it crosses the horizon. */
        fun cross(a: Long, b: Long, up: Boolean): Long {
            var lo = a; var hi = b
            while (hi - lo > 200) { val m = (lo + hi) / 2; if ((el(m) > 0) == up) hi = m else lo = m }
            return hi
        }
        val out = mutableListOf<SatPass>()
        // A pass under way now is shown from its own rise.
        var t = from
        if (el(t) > 0) { val limit = from - 3 * 3_600_000L; while (t > limit && el(t) > 0) t -= STEP }
        var below = el(t) <= 0
        var rise = t
        while (t < until || !below) {
            val next = t + STEP
            val e = el(next)
            if (below && e > 0) { rise = cross(t, next, true); below = false }
            else if (!below && e <= 0) {
                val set = cross(t, next, false)
                below = true
                // The highest point: the elevation has one maximum in a pass.
                var a = rise; var b = set
                while (b - a > 500) { val m1 = a + (b - a) / 3; val m2 = b - (b - a) / 3; if (el(m1) < el(m2)) a = m1 else b = m2 }
                val top = (a + b) / 2
                val max = el(top)
                if (set > from && max >= minEl && rise < until)
                    out += SatPass(this, rise, set, top, look(qth, rise)!!.azimuth, look(qth, top)!!.azimuth, look(qth, set)!!.azimuth, max)
            }
            t = next
            if (t - from > 10 * 86_400_000L) break
        }
        return out
    }

    private companion object {
        const val A = 6378.137
        const val E2 = 0.00669437999014
        const val EARTH_TURN = 7.292115e-5
        const val STEP = 30_000L

        /** Greenwich mean sidereal time, radians (IAU 1982; UT1 taken as UTC, under a second apart). */
        fun gmst(ms: Long): Double {
            val t = (ms / 86_400_000.0 + 2440587.5 - 2451545.0) / 36525
            val s = 67310.54841 + (876600.0 * 3600 + 8640184.812866) * t + 0.093104 * t * t - 6.2e-6 * t * t * t
            return (s.mod(86400.0) / 86400 * 2 * PI)
        }
    }
}

/**
 * "Спутники": orbits from CelesTrak, frequencies from SatNOGS DB (CC BY-SA 4.0), passes computed here without a network.
 * CelesTrak allows one download per update (two hours) and wants programs to stop at any refusal: the file is kept and
 * asked for once a day, after a refusal not before two hours.
 */
object Satellites {
    const val ORBITS = "https://celestrak.org/NORAD/elements/gp.php?GROUP=amateur&FORMAT=csv"
    const val FREQUENCIES = "https://db.satnogs.org/api/transmitters/?format=json&satellite__norad_cat_id="
    const val DAY = 86_400_000L
    private const val PAUSE = 2 * 3_600_000L

    /** Satellites with a transponder or a repeater on the air (SatNOGS DB, December 2026): what «Рабочие» shows. */
    val WORKING = setOf(25544, 7530, 24278, 27607, 22825, 39444, 43017, 43803, 44909, 43678, 44881, 61781)

    /** SAT_NAME by NORAD number where the catalogue calls it otherwise: the list of LoTW's own configuration file. */
    val LOTW: Map<Int, String> = mapOf(
        25544 to "ARISS", 7530 to "AO-7", 24278 to "FO-29", 27607 to "SO-50", 22825 to "AO-27", 39444 to "AO-73", 43017 to "AO-91",
        43803 to "JO-97", 44909 to "RS-44", 43678 to "PO-101", 44881 to "TO-108", 61781 to "AO-123",
        40967 to "AO-85", 41847 to "CAS-2T", 43700 to "QO-100", 23439 to "RS-15", 59112 to "SONATE",
        63217 to "TEV2-1", 63219 to "TEV2-2", 63218 to "TEV2-3", 63213 to "TEV2-4", 63214 to "TEV2-5", 63215 to "TEV2-6",
        63238 to "TEV2-7", 63239 to "TEV2-8", 63237 to "TEV2-9",
    )

    /** Received (or to be sent) frequency shifted by the motion: + while it comes nearer. For the uplink take it with the minus. */
    fun doppler(hz: Long, rangeRate: Double): Long = Math.round(-hz * rangeRate / 299_792.458)

    fun parseOrbits(csv: String): List<Satellite> {
        val lines = csv.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val head = lines.firstOrNull()?.split(',') ?: return emptyList()
        if ("NORAD_CAT_ID" !in head || "MEAN_MOTION" !in head) return emptyList()
        return lines.drop(1).mapNotNull { l ->
            val v = l.split(',')
            fun s(k: String) = v.getOrNull(head.indexOf(k)).orEmpty()
            fun d(k: String) = s(k).toDoubleOrNull()
            runCatching {
                val epoch = LocalDateTime.parse(s("EPOCH").removeSuffix("Z"))
                Satellite(SatElements(
                    s("OBJECT_NAME"), s("NORAD_CAT_ID").toInt(), epoch.toEpochSecond(ZoneOffset.UTC) * 1000.0 + epoch.nano / 1e6, d("MEAN_MOTION")!!,
                    d("ECCENTRICITY")!!, d("INCLINATION")!!, d("RA_OF_ASC_NODE")!!, d("ARG_OF_PERICENTER")!!, d("MEAN_ANOMALY")!!, d("BSTAR") ?: 0.0,
                ))
            }.getOrNull()
        }.distinctBy { it.norad }
    }

    /** Working transmitters only: voice both ways first, then the rest one can work through; the newest word first. */
    fun parseTransmitters(json: String): List<SatTransmitter> = ((MiniJson.parse(json) as? List<*>).orEmpty()).mapNotNull { e ->
        val m = e as? Map<*, *> ?: return@mapNotNull null
        if (m["status"] != "active" || m["alive"] == false) return@mapNotNull null
        fun hz(k: String) = (m[k] as? Number)?.toLong()?.takeIf { it > 0 }
        val t = SatTransmitter(
            (m["description"] as? String).orEmpty(), (m["mode"] as? String).orEmpty(), hz("uplink_low"), hz("uplink_high"), hz("downlink_low"), hz("downlink_high"), m["invert"] == true,
            (m["updated"] as? String).orEmpty(),
        )
        t.takeIf { it.uplink != null || it.downlink != null }
    }.sortedWith(compareByDescending<SatTransmitter> { it.twoWay && it.voice }.thenByDescending { it.twoWay }.thenByDescending { it.updated })

    /** What a contact through [t] of [s] puts on the card: the middle of the transponder both ways, our side the uplink. */
    data class Card(val freqMhz: String, val band: String, val mode: String?, val adif: Map<String, String>)

    fun card(s: Satellite, t: SatTransmitter?, mode: String): Card {
        fun middle(a: Long?, b: Long?) = a?.let { (it + (b ?: it)) / 2 }
        fun band(hz: Long?) = hz?.let { bandForFreq(it / 1e6) }.orEmpty()
        val up = middle(t?.uplink, t?.uplinkHigh)
        val down = middle(t?.downlink, t?.downlinkHigh)
        val m = when (t?.mode?.uppercase()) {
            "FM", "FMN" -> "FM"
            "CW" -> "CW"
            // A linear transponder carries both; the telegraph stays the telegraph.
            "USB", "LSB", "SSB" -> if (mode == "CW") "CW" else "SSB"
            else -> null
        }
        return Card(up?.let { CatFormat.mhz(it) }.orEmpty(), band(up), m, buildMap {
            put("PROP_MODE", "SAT")
            put("SAT_NAME", s.adif)
            if (down != null) { put("FREQ_RX", CatFormat.mhz(down)); put("BAND_RX", band(down)) }
        })
    }

    /** The path over the ground between two moments, cut where it crosses the 180th meridian. */
    fun track(s: Satellite, from: Long, until: Long): List<List<LatLon>> {
        val out = mutableListOf<MutableList<LatLon>>()
        var t = from
        while (t <= until) {
            val p = s.under(t) ?: return emptyList()
            val last = out.lastOrNull()?.last()
            if (last == null || kotlin.math.abs(last.lon - p.lon) > 180) out += mutableListOf(p) else out.last() += p
            t += 60_000
        }
        return out
    }

    /** Passes of [sats] over [qth], soonest first. */
    fun passes(sats: List<Satellite>, qth: LatLon, from: Long, hours: Int = 24, minEl: Double = 5.0): List<SatPass> =
        sats.flatMap { it.passes(qth, from, from + hours * 3_600_000L, minEl) }.sortedBy { it.rise }

    /** The orbits kept in [dir], and when they were fetched (0 — never). */
    fun kept(dir: File): Pair<List<Satellite>, Long> {
        val f = File(dir, "orbits.csv")
        return (runCatching { parseOrbits(f.readText()) }.getOrNull().orEmpty()) to (if (f.exists()) f.lastModified() else 0L)
    }

    /** Fetches the orbits when the kept ones are a day old; a refusal is remembered. Returns true when new ones came. Blocks. */
    fun refresh(dir: File, ua: String, now: Long = System.currentTimeMillis(), get: (String, String) -> String = ::download): Boolean {
        val f = File(dir, "orbits.csv")
        val tried = File(dir, "orbits.tried")
        if (f.exists() && now - f.lastModified() in 0 until DAY) return false
        if (tried.exists() && now - tried.lastModified() in 0 until PAUSE) return false
        dir.mkdirs()
        tried.writeText(""); tried.setLastModified(now)
        val text = try { get(ORBITS, ua) } catch (e: IOException) {
            // Not a refusal but no connection: asked again as soon as it is wanted.
            if (e.message?.startsWith("HTTP ") != true) tried.delete()
            throw e
        }
        if (parseOrbits(text).isEmpty()) throw IOException("CelesTrak")
        val tmp = File(dir, "orbits.tmp")
        tmp.writeText(text)
        if (!tmp.renameTo(f)) { f.delete(); if (!tmp.renameTo(f)) throw IOException("orbits.csv") }
        f.setLastModified(now)
        return true
    }

    /** The frequencies of [norad]: kept for a week; an old copy is better than none. Blocks. */
    fun transmitters(dir: File, norad: Int, ua: String, now: Long = System.currentTimeMillis(), get: (String, String) -> String = ::download): List<SatTransmitter> {
        val f = File(dir, "tx-$norad.json")
        if (f.exists() && now - f.lastModified() < 7 * DAY) runCatching { return parseTransmitters(f.readText()) }
        return try {
            val text = get(FREQUENCIES + norad, ua)
            parseTransmitters(text).also { dir.mkdirs(); f.writeText(text) }
        } catch (e: Exception) {
            if (f.exists()) parseTransmitters(f.readText()) else throw e
        }
    }

    /** A connection broken off before the answer is tried twice more; an answer, whatever it is, never. */
    private fun download(url: String, ua: String): String {
        repeat(2) {
            try { return once(url, ua) } catch (e: IOException) {
                if (e !is javax.net.ssl.SSLException && e !is java.net.SocketException) throw e
                Thread.sleep(700)
            }
        }
        return once(url, ua)
    }

    private fun once(url: String, ua: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 10_000; c.readTimeout = 20_000
            c.setRequestProperty("User-Agent", ua)
            c.setRequestProperty("Accept-Encoding", "gzip")
            if (c.responseCode != 200) throw IOException("HTTP ${c.responseCode}")
            val raw = if (c.contentEncoding.equals("gzip", ignoreCase = true)) GZIPInputStream(c.inputStream) else c.inputStream
            return raw.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            c.disconnect()
        }
    }
}
