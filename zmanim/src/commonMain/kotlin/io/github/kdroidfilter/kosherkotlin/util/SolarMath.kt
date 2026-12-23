package io.github.kdroidfilter.kosherkotlin.util

import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.number
import kotlinx.datetime.toLocalDateTime
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.tan
import kotlin.time.Instant

// The formulas the calculators share. The order of the operations is that of KosherJava, on purpose: rearranging them
// changes the last bits of the results, and with them the comparison with the original.

internal const val JULIAN_DAY_JAN_1_2000: Double = 2451545.0
internal const val JULIAN_DAYS_PER_CENTURY: Double = 36525.0

internal const val GEOMETRIC_ZENITH: Double = 90.0

internal fun toRadians(degrees: Double): Double = degrees * 0.017453292519943295
internal fun toDegrees(radians: Double): Double = radians * 57.29577951308232

internal fun sinDegrees(degrees: Double): Double = sin(toRadians(degrees))
internal fun cosDegrees(degrees: Double): Double = cos(toRadians(degrees))
internal fun tanDegrees(degrees: Double): Double = tan(toRadians(degrees))
internal fun acosDegrees(ratio: Double): Double = toDegrees(acos(ratio))
internal fun asinDegrees(ratio: Double): Double = toDegrees(asin(ratio))

/** [value] brought into `[0, modulus)`. */
internal fun wrap(value: Double, modulus: Double): Double = (value % modulus + modulus) % modulus

internal enum class SolarEvent { SUNRISE, SUNSET, NOON, MIDNIGHT }

/** The Julian day of 0:00 UTC of [date]. */
internal fun julianDay(date: LocalDate): Double {
    var year = date.year
    var month = date.month.number
    if (month <= 2) {
        year -= 1
        month += 12
    }
    val a = year / 100
    val b = 2 - a + a / 4
    return floor(365.25 * (year + 4716)) + floor(30.6001 * (month + 1)) + date.day + b - 1524.5
}

/** [instant] as the Julian day of its UTC date and the elapsed fraction of that date. */
internal inline fun <T> julianDayAndFraction(instant: Instant, block: (julianDay: Double, fractionalDay: Double) -> T): T {
    val utc = instant.toLocalDateTime(TimeZone.UTC)
    val fractionalDay = (utc.hour + (utc.minute + (utc.second + utc.nanosecond / 1_000_000_000.0) / 60.0) / 60.0) / 24.0
    return block(julianDay(utc.date), fractionalDay)
}

/** The equation of time in minutes and the declination in degrees, at one moment. */
internal class SunCoordinates(val equationOfTime: Double, val declination: Double)

/** The solar elevation, corrected for refraction, or the azimuth, by the formulas of the NOAA spreadsheet. */
internal fun solarElevationOrAzimuth(sun: SunCoordinates, fractionalDay: Double, geoLocation: GeoLocation, isAzimuth: Boolean): Double {
    val latitude = geoLocation.latitude
    val declination = sun.declination
    val trueSolarTime = ((fractionalDay + sun.equationOfTime / 1440.0 + geoLocation.longitude / 360.0) + 2) % 1
    val hourAngle = trueSolarTime * 2 * PI - PI
    val cosZenith = sinDegrees(latitude) * sinDegrees(declination) + cosDegrees(latitude) * cosDegrees(declination) * cos(hourAngle)
    val zenith = acosDegrees(cosZenith.coerceIn(-1.0, 1.0))
    if (!isAzimuth) return (90.0 - zenith) + refractionAt(90.0 - zenith)

    val denominator = cosDegrees(latitude) * sinDegrees(zenith)
    val azimuth = if (abs(denominator) > 0.001) {
        val ratio = (sinDegrees(latitude) * cosDegrees(zenith) - sinDegrees(declination)) / denominator
        180 - acosDegrees(ratio.coerceIn(-1.0, 1.0)) * (if (hourAngle > 0) -1 else 1)
    } else {
        if (latitude > 0) 180.0 else 0.0
    }
    return (azimuth + 360) % 360
}

private fun refractionAt(elevation: Double): Double {
    if (elevation > 85.0) return 0.0
    val te = tanDegrees(elevation)
    val correction = when {
        elevation > 5.0 -> 58.1 / te - 0.07 / te.pow(3.0) + 0.000086 / te.pow(5.0)
        elevation > -0.575 -> 1735.0 + elevation * (-518.2 + elevation * (103.4 + elevation * (-12.79 + 0.711 * elevation)))
        else -> -20.774 / te
    }
    return correction / 3600.0
}

/**
 * The UTC hour at which the sun is due east (90°) or due west (270°), or `NaN` where it never is. [sunAt] takes a time
 * in days from 0:00 UTC; [iterations] differs from one calculator to the other.
 */
internal inline fun timeAtAzimuth(
    geoLocation: GeoLocation,
    azimuth: Double,
    iterations: Int,
    sunAt: (days: Double) -> SunCoordinates,
): Double {
    require(azimuth == 90.0 || azimuth == 270.0) { "The azimuth must be 90 or 270. Other values are not supported" }
    val solarNoonBase = 0.5 - (geoLocation.longitude / 360.0)
    var days = solarNoonBase + (if (azimuth == 90.0) 0.25 else 0.75)
    repeat(iterations) {
        val sun = sunAt(days)
        val ratio = tanDegrees(sun.declination) / tanDegrees(geoLocation.latitude)
        if (ratio.isNaN() || ratio > 1.0 || ratio < -1.0) return Double.NaN // tropics, poles and equator
        val offset = (if (azimuth == 90.0) -1.0 else 1.0) * (acosDegrees(ratio) / 360.0)
        days = solarNoonBase + offset - (sun.equationOfTime / 1440.0)
    }
    return wrap(days * 24.0, 24.0)
}

/** The sum of a VSOP87 series, see [Vsop87], at [tau] Julian millennia. */
internal fun sumSeries(series: Array<DoubleArray>, tau: Double): Double {
    var total = 0.0
    var tauPower = 1.0
    for (terms in series) {
        var sum = 0.0
        var i = 0
        while (i < terms.size) {
            sum += terms[i] * cos(terms[i + 1] + terms[i + 2] * tau)
            i += 3
        }
        total += sum * tauPower
        tauPower *= tau
    }
    return total / 1.0e8
}
