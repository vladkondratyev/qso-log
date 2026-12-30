package ru.r3xed.qsolog.data

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Mean elements of an orbit as CelesTrak publishes them (GP data): degrees, revolutions a day. */
data class SatElements(
    val name: String, val norad: Int, val epochMs: Double, val meanMotion: Double, val eccentricity: Double,
    val inclination: Double, val raan: Double, val argPerigee: Double, val meanAnomaly: Double, val bstar: Double,
)

/**
 * SGP4, the model the elements are made for (Spacetrack Report No. 3 as revised by Vallado and others, 2006; WGS-72), for
 * near-earth orbits: a period under 225 minutes. The deep-space part is left out, [of] gives null for such a satellite.
 */
class Sgp4 private constructor(e: SatElements) {
    private val ecco = e.eccentricity
    private val inclo = e.inclination * RAD
    private val nodeo = e.raan * RAD
    private val argpo = e.argPerigee * RAD
    private val mo = e.meanAnomaly * RAD
    private val bstar = e.bstar

    private val cosio = cos(inclo)
    private val sinio = sin(inclo)
    private val cosio2 = cosio * cosio
    private val con42 = 1 - 5 * cosio2
    private val con41 = -con42 - cosio2 - cosio2
    private val x1mth2 = 1 - cosio2
    private val x7thm1 = 7 * cosio2 - 1
    private val eccsq = ecco * ecco
    private val omeosq = 1 - eccsq
    private val rteosq = sqrt(omeosq)

    /** The mean motion without Kozai's correction, rad/min, and the semi-major axis, earth radii. */
    private val no: Double
    private val ao: Double

    private val simple: Boolean
    private val eta: Double
    private val cc1: Double
    private val cc4: Double
    private val cc5: Double
    private val mdot: Double
    private val argpdot: Double
    private val nodedot: Double
    private val omgcof: Double
    private val xmcof: Double
    private val nodecf: Double
    private val t2cof: Double
    private val xlcof: Double
    private val aycof: Double
    private val delmo: Double
    private val sinmao: Double
    private var d2 = 0.0
    private var d3 = 0.0
    private var d4 = 0.0
    private var t3cof = 0.0
    private var t4cof = 0.0
    private var t5cof = 0.0

    init {
        val kozai = e.meanMotion * 2 * PI / 1440
        val ak = (XKE / kozai).pow(2.0 / 3)
        val d1 = 0.75 * J2 * (3 * cosio2 - 1) / (rteosq * omeosq)
        var del = d1 / (ak * ak)
        val adel = ak * (1 - del * del - del * (1.0 / 3 + 134 * del * del / 81))
        del = d1 / (adel * adel)
        no = kozai / (1 + del)
        ao = (XKE / no).pow(2.0 / 3)
        val po = ao * omeosq
        val posq = po * po
        val rp = ao * (1 - ecco)
        simple = rp < 220 / RE + 1
        val perige = (rp - 1) * RE
        var sfour = 78 / RE + 1
        var qzms24 = ((120 - 78) / RE).pow(4)
        if (perige < 156) {
            sfour = if (perige < 98) 20.0 else perige - 78
            qzms24 = ((120 - sfour) / RE).pow(4)
            sfour = sfour / RE + 1
        }
        val pinvsq = 1 / posq
        val tsi = 1 / (ao - sfour)
        eta = ao * ecco * tsi
        val etasq = eta * eta
        val eeta = ecco * eta
        val psisq = abs(1 - etasq)
        val coef = qzms24 * tsi.pow(4)
        val coef1 = coef / psisq.pow(3.5)
        val cc2 = coef1 * no * (ao * (1 + 1.5 * etasq + eeta * (4 + etasq)) + 0.375 * J2 * tsi / psisq * con41 * (8 + 3 * etasq * (8 + etasq)))
        cc1 = bstar * cc2
        val cc3 = if (ecco > 1e-4) -2 * coef * tsi * J3OJ2 * no * sinio / ecco else 0.0
        cc4 = 2 * no * coef1 * ao * omeosq * (eta * (2 + 0.5 * etasq) + ecco * (0.5 + 2 * etasq) -
            J2 * tsi / (ao * psisq) * (-3 * con41 * (1 - 2 * eeta + etasq * (1.5 - 0.5 * eeta)) + 0.75 * x1mth2 * (2 * etasq - eeta * (1 + etasq)) * cos(2 * argpo)))
        cc5 = 2 * coef1 * ao * omeosq * (1 + 2.75 * (etasq + eeta) + eeta * etasq)
        val cosio4 = cosio2 * cosio2
        val temp1 = 1.5 * J2 * pinvsq * no
        val temp2 = 0.5 * temp1 * J2 * pinvsq
        val temp3 = -0.46875 * J4 * pinvsq * pinvsq * no
        mdot = no + 0.5 * temp1 * rteosq * con41 + 0.0625 * temp2 * rteosq * (13 - 78 * cosio2 + 137 * cosio4)
        argpdot = -0.5 * temp1 * con42 + 0.0625 * temp2 * (7 - 114 * cosio2 + 395 * cosio4) + temp3 * (3 - 36 * cosio2 + 49 * cosio4)
        val xhdot1 = -temp1 * cosio
        nodedot = xhdot1 + (0.5 * temp2 * (4 - 19 * cosio2) + 2 * temp3 * (3 - 7 * cosio2)) * cosio
        omgcof = bstar * cc3 * cos(argpo)
        xmcof = if (ecco > 1e-4) -2.0 / 3 * coef * bstar / eeta else 0.0
        nodecf = 3.5 * omeosq * xhdot1 * cc1
        t2cof = 1.5 * cc1
        xlcof = -0.25 * J3OJ2 * sinio * (3 + 5 * cosio) / (if (abs(cosio + 1) > 1.5e-12) 1 + cosio else 1.5e-12)
        aycof = -0.5 * J3OJ2 * sinio
        delmo = (1 + eta * cos(mo)).pow(3)
        sinmao = sin(mo)
        if (!simple) {
            val cc1sq = cc1 * cc1
            d2 = 4 * ao * tsi * cc1sq
            val temp = d2 * tsi * cc1 / 3
            d3 = (17 * ao + sfour) * temp
            d4 = 0.5 * temp * ao * tsi * (221 * ao + 31 * sfour) * cc1
            t3cof = d2 + 2 * cc1sq
            t4cof = 0.25 * (3 * d3 + cc1 * (12 * d2 + 10 * cc1sq))
            t5cof = 0.2 * (3 * d4 + 12 * cc1 * d3 + 6 * d2 * d2 + 15 * cc1sq * (2 * d2 + cc1sq))
        }
    }

    /** Position (km) and velocity (km/s) [t] minutes from the epoch in the TEME frame: x y z vx vy vz; null — it has come down. */
    fun at(t: Double): DoubleArray? {
        val xmdf = mo + mdot * t
        val argpdf = argpo + argpdot * t
        val t2 = t * t
        val nodem = nodeo + nodedot * t + nodecf * t2
        var argpm = argpdf
        var mm = xmdf
        var tempa = 1 - cc1 * t
        var tempe = bstar * cc4 * t
        var templ = t2cof * t2
        if (!simple) {
            val delomg = omgcof * t
            val delm = xmcof * ((1 + eta * cos(xmdf)).pow(3) - delmo)
            mm = xmdf + delomg + delm
            argpm = argpdf - delomg - delm
            val t3 = t2 * t
            val t4 = t3 * t
            tempa -= d2 * t2 + d3 * t3 + d4 * t4
            tempe += bstar * cc5 * (sin(mm) - sinmao)
            templ += t3cof * t3 + t4 * (t4cof + t * t5cof)
        }
        val am = ao * tempa * tempa
        val nm = XKE / am.pow(1.5)
        val em = (ecco - tempe).coerceAtLeast(1e-6)
        if (em >= 1 || am < 0.95) return null
        mm += no * templ
        val axnl = em * cos(argpm)
        var temp = 1 / (am * (1 - em * em))
        val aynl = em * sin(argpm) + temp * aycof
        val xl = mm + argpm + nodem + temp * xlcof * axnl
        // Kepler's equation.
        val u = (xl - nodem).mod(2 * PI)
        var eo1 = u
        var sineo1 = 0.0
        var coseo1 = 0.0
        for (k in 1..10) {
            sineo1 = sin(eo1)
            coseo1 = cos(eo1)
            val step = ((u - aynl * coseo1 + axnl * sineo1 - eo1) / (1 - coseo1 * axnl - sineo1 * aynl)).coerceIn(-0.95, 0.95)
            eo1 += step
            if (abs(step) < 1e-12) break
        }
        val ecose = axnl * coseo1 + aynl * sineo1
        val esine = axnl * sineo1 - aynl * coseo1
        val el2 = axnl * axnl + aynl * aynl
        val pl = am * (1 - el2)
        if (pl < 0) return null
        val rl = am * (1 - ecose)
        val rdotl = sqrt(am) * esine / rl
        val rvdotl = sqrt(pl) / rl
        val betal = sqrt(1 - el2)
        temp = esine / (1 + betal)
        val sinu = am / rl * (sineo1 - aynl - axnl * temp)
        val cosu = am / rl * (coseo1 - axnl + aynl * temp)
        val sin2u = 2 * sinu * cosu
        val cos2u = 1 - 2 * sinu * sinu
        val t1 = 0.5 * J2 / pl
        val tt = t1 / pl
        val mrt = rl * (1 - 1.5 * tt * betal * con41) + 0.5 * t1 * x1mth2 * cos2u
        if (mrt < 1) return null
        val su = atan2(sinu, cosu) - 0.25 * tt * x7thm1 * sin2u
        val node = nodem + 1.5 * tt * cosio * sin2u
        val inc = inclo + 1.5 * tt * cosio * sinio * cos2u
        val mvt = rdotl - nm * t1 * x1mth2 * sin2u / XKE
        val rvdot = rvdotl + nm * t1 * (x1mth2 * cos2u + 1.5 * con41) / XKE
        val sinsu = sin(su); val cossu = cos(su)
        val snod = sin(node); val cnod = cos(node)
        val sini = sin(inc); val cosi = cos(inc)
        val xmx = -snod * cosi
        val xmy = cnod * cosi
        val ux = xmx * sinsu + cnod * cossu
        val uy = xmy * sinsu + snod * cossu
        val uz = sini * sinsu
        val vx = xmx * cossu - cnod * sinsu
        val vy = xmy * cossu - snod * sinsu
        val vz = sini * cossu
        val r = mrt * RE
        val v = RE * XKE / 60
        return doubleArrayOf(r * ux, r * uy, r * uz, (mvt * ux + rvdot * vx) * v, (mvt * uy + rvdot * vy) * v, (mvt * uz + rvdot * vz) * v)
    }

    companion object {
        private const val RAD = PI / 180
        private const val MU = 398600.8
        const val RE = 6378.135
        private val XKE = 60 / sqrt(RE * RE * RE / MU)
        private const val J2 = 0.001082616
        private const val J3 = -0.00000253881
        private const val J4 = -0.00000165597
        private const val J3OJ2 = J3 / J2

        fun of(e: SatElements): Sgp4? = if (e.meanMotion <= 6.4 || e.eccentricity !in 0.0..0.99) null else Sgp4(e)
    }
}
