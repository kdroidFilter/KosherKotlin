package io.github.kdroidfilter.kosherkotlin.util

import kotlinx.datetime.LocalDate
import kotlin.math.acos
import kotlin.time.Instant

/**
 * The algorithm of the [US National Oceanic and Atmospheric Administration](https://gml.noaa.gov/grad/solcalc/), the
 * lower accuracy one of *Astronomical Algorithms* by Jean Meeus. It is the default calculator: within a few seconds of the
 * [SPACalculator] and by far the fastest.
 *
 * @author © Eliyahu Hershfeld 2011 - 2026, for KosherJava
 */
class NOAACalculator : AstronomicalCalculator() {

    override val calculatorName: String
        get() = "US National Oceanic and Atmospheric Administration Algorithm"

    override val isResultCacheable: Boolean get() = true

    override fun copy(): NOAACalculator = copySettingsTo(NOAACalculator())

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
    private class Noon(val julianDay: Double, val longitude: Double, val minutes: Double, val sun: SunCoordinates)

    private var lastNoon: Noon? = null

    private fun noonOf(julianDay: Double, longitude: Double): Noon {
        lastNoon?.let { if (it.julianDay == julianDay && it.longitude == longitude) return it }
        val minutes = transitMinutes(julianDay, longitude, 720)
        return Noon(julianDay, longitude, minutes, sunAt(julianDay + minutes / 1440.0)).also { lastNoon = it }
    }

    /** The UTC hours of the sunrise or sunset through [zenith]. */
    private fun riseOrSet(date: LocalDate, geoLocation: GeoLocation, zenith: Double, isSunrise: Boolean): Double {
        val julianDay = julianDay(date)
        val latitude = geoLocation.latitude
        val longitude = -geoLocation.longitude // positive to the west

        // First pass, with the sun of noon. Near the poles, the sun may only reach the zenith close to midnight.
        val noon = noonOf(julianDay, longitude)
        var sun = noon.sun
        var hourAngle = hourAngle(latitude, sun.declination, zenith, isSunrise)
        if (hourAngle.isNaN()) {
            val midnight = noon.minutes + (if (isSunrise) -720 else 720)
            sun = sunAt(julianDay + midnight / 1440.0)
            hourAngle = hourAngle(latitude, sun.declination, zenith, isSunrise)
            if (hourAngle.isNaN()) return Double.NaN
        }
        val firstPass = 720 + 4 * (longitude - toDegrees(hourAngle)) - sun.equationOfTime

        // Second pass, with the sun of the first result
        sun = sunAt(julianDay + firstPass / 1440.0)
        hourAngle = hourAngle(latitude, sun.declination, zenith, isSunrise)
        val minutes = 720 + 4 * (longitude - toDegrees(hourAngle)) - sun.equationOfTime
        return wrap(minutes / 60, 24.0)
    }

    private fun hourAngle(latitude: Double, declination: Double, zenith: Double, isSunrise: Boolean): Double {
        val ratio = cosDegrees(zenith) / (cosDegrees(latitude) * cosDegrees(declination)) -
            tanDegrees(latitude) * tanDegrees(declination)
        val hourAngle = acos(ratio)
        return if (isSunrise) hourAngle else -hourAngle
    }

    /** The minutes from 0:00 UTC to solar noon, for a [base] of 720, or to the midnight after it, for 1440. */
    private fun transitMinutes(julianDay: Double, longitude: Double, base: Int): Double {
        var minutes = (longitude * 4) - equationOfTimeAt(julianDay + longitude / 360.0)
        repeat(2) {
            minutes = base + (longitude * 4) - equationOfTimeAt(julianDay + minutes / 1440.0)
        }
        return minutes
    }

    private fun equationOfTimeAt(julianDay: Double): Double = sunAt(julianDay).equationOfTime

    /** The equation of time and the declination share most of their terms. */
    private fun sunAt(julianDay: Double): SunCoordinates {
        val jc = (julianDay - JULIAN_DAY_JAN_1_2000) / JULIAN_DAYS_PER_CENTURY

        val meanLongitude = wrap(280.46646 + jc * (36000.76983 + 0.0003032 * jc), 360.0)
        val meanAnomaly = 357.52911 + jc * (35999.05029 - 0.0001537 * jc)
        val eccentricity = 0.016708634 - jc * (0.000042037 + 0.0000001267 * jc)
        val sinAnomaly = sinDegrees(meanAnomaly)
        val sin2Anomaly = sinDegrees(meanAnomaly + meanAnomaly)
        val sin3Anomaly = sinDegrees(meanAnomaly + meanAnomaly + meanAnomaly)
        val center = sinAnomaly * (1.914602 - jc * (0.004817 + 0.000014 * jc)) + sin2Anomaly * (0.019993 - 0.000101 * jc) +
            sin3Anomaly * 0.000289
        val omega = 125.04 - 1934.136 * jc
        val apparentLongitude = (meanLongitude + center) - 0.00569 - 0.00478 * sinDegrees(omega)

        val obliquitySeconds = 21.448 - jc * (46.8150 + jc * (0.00059 - jc * (0.001813)))
        val meanObliquity = 23.0 + (26.0 + (obliquitySeconds / 60.0)) / 60.0
        val obliquity = meanObliquity + 0.00256 * cosDegrees(omega)

        val declination = asinDegrees(sinDegrees(obliquity) * sinDegrees(apparentLongitude))

        var y = tanDegrees(obliquity / 2.0)
        y *= y
        val sin2Longitude = sinDegrees(2.0 * meanLongitude)
        val cos2Longitude = cosDegrees(2.0 * meanLongitude)
        val sin4Longitude = sinDegrees(4.0 * meanLongitude)
        val equationOfTime = y * sin2Longitude - 2.0 * eccentricity * sinAnomaly +
            4.0 * eccentricity * y * sinAnomaly * cos2Longitude -
            0.5 * y * y * sin4Longitude - 1.25 * eccentricity * eccentricity * sin2Anomaly
        return SunCoordinates(toDegrees(equationOfTime) * 4.0, declination)
    }
}
