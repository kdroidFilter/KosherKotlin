package io.github.kdroidfilter.kosherkotlin.util

import kotlinx.datetime.LocalDate
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.pow
import kotlin.time.Instant

/**
 * The higher accuracy algorithm of *Astronomical Algorithms* by Jean Meeus, on the abridged VSOP87 theory. It is more
 * accurate than the [NOAACalculator], and faster than the [SPACalculator].
 *
 * @author © Eliyahu Hershfeld 2026, for KosherJava
 */
class MeeusCalculator : AstronomicalCalculator() {

    override val calculatorName: String
        get() = "Jean Meeus Higher-Accuracy (VSOP87) Algorithm"

    /** Whether to convert universal time to dynamical time with an estimate of ΔT, about 70 seconds today. On by default. */
    var isApplyDeltaT: Boolean = true
        set(value) {
            field = value
            clearResultCache()
        }

    override val isResultCacheable: Boolean get() = true

    override fun copy(): MeeusCalculator = copySettingsTo(MeeusCalculator()).also { it.isApplyDeltaT = isApplyDeltaT }

    override fun getUTCSunrise(date: LocalDate, geoLocation: GeoLocation, zenith: Double, adjustForElevation: Boolean): Double {
        val elevation = if (adjustForElevation) geoLocation.sunriseElevation else 0.0
        return riseOrSet(date, geoLocation, adjustZenith(zenith, elevation, date), isSunrise = true)
    }

    override fun getUTCSunset(date: LocalDate, geoLocation: GeoLocation, zenith: Double, adjustForElevation: Boolean): Double {
        val elevation = if (adjustForElevation) geoLocation.sunsetElevation else 0.0
        return riseOrSet(date, geoLocation, adjustZenith(zenith, elevation, date), isSunrise = false)
    }

    override fun getUTCNoon(date: LocalDate, geoLocation: GeoLocation): Double =
        wrap(transitMinutes(julianDay(date), -geoLocation.longitude, 720) / 60, 24.0)

    override fun getUTCMidnight(date: LocalDate, geoLocation: GeoLocation): Double =
        wrap(transitMinutes(julianDay(date), -geoLocation.longitude, 1440) / 60, 24.0)

    override fun getTimeAtAzimuth(date: LocalDate, geoLocation: GeoLocation, azimuth: Double): Double {
        val julianDay = julianDay(date)
        return timeAtAzimuth(geoLocation, azimuth, iterations = 3) { sunAt(julianDay + it) }
    }

    override fun getSolarElevation(instant: Instant, geoLocation: GeoLocation): Double =
        julianDayAndFraction(instant) { julianDay, fraction ->
            solarElevationOrAzimuth(sunAt(julianDay + fraction), fraction, geoLocation, isAzimuth = false)
        }

    override fun getSolarAzimuth(instant: Instant, geoLocation: GeoLocation): Double =
        julianDayAndFraction(instant) { julianDay, fraction ->
            solarElevationOrAzimuth(sunAt(julianDay + fraction), fraction, geoLocation, isAzimuth = true)
        }

    /** What every zenith of a day starts from: solar noon, and the sun at that time. */
    private class Noon(
        val julianDay: Double,
        val longitude: Double,
        val applyDeltaT: Boolean,
        val minutes: Double,
        val sun: SunCoordinates,
    )

    private var lastNoon: Noon? = null

    private fun noonOf(julianDay: Double, longitude: Double): Noon {
        val applyDeltaT = isApplyDeltaT
        lastNoon?.let { if (it.julianDay == julianDay && it.longitude == longitude && it.applyDeltaT == applyDeltaT) return it }
        val minutes = transitMinutes(julianDay, longitude, 720)
        return Noon(julianDay, longitude, applyDeltaT, minutes, sunAt(julianDay + minutes / 1440.0)).also { lastNoon = it }
    }

    private fun riseOrSet(date: LocalDate, geoLocation: GeoLocation, zenith: Double, isSunrise: Boolean): Double {
        val julianDay = julianDay(date)
        val latitude = geoLocation.latitude
        val longitude = -geoLocation.longitude // positive to the west

        val noon = noonOf(julianDay, longitude)
        var sun = noon.sun
        var hourAngle = hourAngle(latitude, sun.declination, zenith, isSunrise)
        if (hourAngle.isNaN()) { // near the poles, the sun may only reach the zenith close to midnight
            val midnight = noon.minutes + (if (isSunrise) -720 else 720)
            sun = sunAt(julianDay + midnight / 1440.0)
            hourAngle = hourAngle(latitude, sun.declination, zenith, isSunrise)
        }
        if (hourAngle.isNaN()) return Double.NaN
        var minutes = 720 + (4 * (longitude - toDegrees(hourAngle))) - sun.equationOfTime
        repeat(2) {
            sun = sunAt(julianDay + minutes / 1440.0)
            hourAngle = hourAngle(latitude, sun.declination, zenith, isSunrise)
            if (hourAngle.isNaN()) return Double.NaN
            minutes = 720 + (4 * (longitude - toDegrees(hourAngle))) - sun.equationOfTime
        }
        return wrap(minutes / 60, 24.0)
    }

    private fun hourAngle(latitude: Double, declination: Double, zenith: Double, isSunrise: Boolean): Double {
        val ratio = cosDegrees(zenith) / (cosDegrees(latitude) * cosDegrees(declination)) -
            tanDegrees(latitude) * tanDegrees(declination)
        if (ratio < -1.0 || ratio > 1.0) return Double.NaN
        val hourAngle = acos(ratio)
        return if (isSunrise) hourAngle else -hourAngle
    }

    /** The minutes from 0:00 UTC to solar noon, for a [base] of 720, or to the midnight after it, for 1440. */
    private fun transitMinutes(julianDay: Double, longitude: Double, base: Int): Double {
        var minutes = base + (longitude * 4) - sunAt(julianDay + longitude / 360.0).equationOfTime
        repeat(3) {
            minutes = base + (longitude * 4) - sunAt(julianDay + minutes / 1440.0).equationOfTime
        }
        return minutes
    }

    /** The equation of time and the declination from one evaluation of the series, which cost far more than the rest. */
    private fun sunAt(julianDay: Double): SunCoordinates {
        val dynamical = if (isApplyDeltaT) julianDay + deltaT(julianDay) / 86400.0 else julianDay
        val jc = (dynamical - JULIAN_DAY_JAN_1_2000) / JULIAN_DAYS_PER_CENTURY
        val tau = jc / 10.0

        // The apparent geocentric longitude and latitude
        var theta = toDegrees(sumSeries(Vsop87.EARTH_L, tau)) + 180.0
        var beta = -toDegrees(sumSeries(Vsop87.EARTH_B, tau))
        val radius = sumSeries(Vsop87.EARTH_R, tau)
        val lambdaPrime = theta - 1.397 * jc - 0.00031 * jc * jc // conversion to the FK5 frame
        val cosPrime = cosDegrees(lambdaPrime)
        val sinPrime = sinDegrees(lambdaPrime)
        val longitudeToFk5 = -0.09033 + 0.03916 * (cosPrime + sinPrime) * tanDegrees(beta)
        val latitudeToFk5 = 0.03916 * (cosPrime - sinPrime)
        theta += longitudeToFk5 / 3600.0
        beta += latitudeToFk5 / 3600.0

        // The nutation, in arc seconds
        val omega = 125.04452 - 1934.136261 * jc + 0.0020708 * jc * jc + jc * jc * jc / 450000.0
        val sunLongitude = 280.4665 + 36000.7698 * jc
        val moonLongitude = 218.3165 + 481267.8813 * jc
        val deltaPsi = -17.20 * sinDegrees(omega) - 1.32 * sinDegrees(2 * sunLongitude) -
            0.23 * sinDegrees(2 * moonLongitude) + 0.21 * sinDegrees(2 * omega)
        val deltaEpsilon = 9.20 * cosDegrees(omega) + 0.57 * cosDegrees(2 * sunLongitude) +
            0.10 * cosDegrees(2 * moonLongitude) - 0.09 * cosDegrees(2 * omega)

        val aberration = -20.4898 / radius
        val lambda = wrap(theta + deltaPsi / 3600.0 + aberration / 3600.0, 360.0)

        val obliquitySeconds = 21.448 - jc * (46.8150 + jc * (0.00059 - jc * 0.001813))
        val epsilon = (23.0 + (26.0 + (obliquitySeconds / 60.0)) / 60.0) + deltaEpsilon / 3600.0
        val sinEpsilon = sinDegrees(epsilon)
        val cosEpsilon = cosDegrees(epsilon)
        val sinLambda = sinDegrees(lambda)

        val declination = asinDegrees(sinDegrees(beta) * cosEpsilon + cosDegrees(beta) * sinEpsilon * sinLambda)

        val rightAscension = wrap(
            toDegrees(atan2(sinLambda * cosEpsilon - tanDegrees(beta) * sinEpsilon, cosDegrees(lambda))), 360.0
        )
        val e = meanLongitude(tau) - 0.0057183 - rightAscension + (deltaPsi / 3600.0) * cosEpsilon
        return SunCoordinates((wrap(e + 180, 360.0) - 180) * 4.0, declination)
    }

    /** ΔT in seconds, after Espenak and Meeus. */
    private fun deltaT(julianDay: Double): Double {
        val year = 2000.0 + (julianDay - JULIAN_DAY_JAN_1_2000) / 365.25
        return when {
            year >= 2005 && year < 2050 -> {
                val t = year - 2000
                62.92 + 0.32217 * t + 0.005589 * t * t
            }
            year >= 1986 && year < 2005 -> {
                val t = year - 2000
                63.86 + 0.3345 * t - 0.060374 * t * t + 0.0017275 * t * t * t + 0.000651814 * t.pow(4.0) +
                    0.00002373599 * t.pow(5.0)
            }
            year >= 1961 && year < 1986 -> {
                val t = year - 1975
                45.45 + 1.067 * t - t * t / 260.0 - t * t * t / 718.0
            }
            year >= 2050 && year < 2150 -> -20 + 32 * ((year - 1820) / 100.0).pow(2.0) - 0.5628 * (2150 - year)
            else -> {
                val u = (year - 1820) / 100.0
                -20 + 32 * u * u
            }
        }
    }

    override fun equals(other: Any?): Boolean = super.equals(other) && isApplyDeltaT == (other as MeeusCalculator).isApplyDeltaT

    override fun hashCode(): Int = 31 * super.hashCode() + isApplyDeltaT.hashCode()
}

/** The mean longitude of the sun, in degrees, at [tau] Julian millennia. */
internal fun meanLongitude(tau: Double): Double = wrap(
    280.4664567 + tau * (360007.6982779 + tau * (0.03032028 + tau * (1.0 / 49931.0 - tau * (1.0 / 15300.0 + tau / 2000000.0)))),
    360.0,
)
