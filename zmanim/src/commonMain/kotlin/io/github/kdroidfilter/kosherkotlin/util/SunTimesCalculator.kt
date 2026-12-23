package io.github.kdroidfilter.kosherkotlin.util

import kotlinx.datetime.LocalDate
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.floor
import kotlin.time.Instant

/**
 * The algorithm of the *Almanac for Computers* of the US Naval Observatory, of 1990. It takes the sun to be the same every
 * year, and is up to two minutes off.
 *
 * @author © Eliyahu Hershfeld 2004 - 2026, for KosherJava
 * @author © Kevin Boone 2000
 */
@Deprecated("Far less accurate than the others, for no gain in speed", ReplaceWith("NOAACalculator"))
class SunTimesCalculator : AstronomicalCalculator() {

    override val calculatorName: String
        get() = "US Naval Almanac Algorithm"

    override val isResultCacheable: Boolean get() = true

    @Suppress("DEPRECATION")
    override fun copy(): SunTimesCalculator = copySettingsTo(SunTimesCalculator())

    override fun getUTCSunrise(date: LocalDate, geoLocation: GeoLocation, zenith: Double, adjustForElevation: Boolean): Double {
        val elevation = if (adjustForElevation) geoLocation.sunriseElevation else 0.0
        return riseOrSet(date, geoLocation, adjustZenith(zenith, elevation, date), isSunrise = true)
    }

    override fun getUTCSunset(date: LocalDate, geoLocation: GeoLocation, zenith: Double, adjustForElevation: Boolean): Double {
        val elevation = if (adjustForElevation) geoLocation.sunsetElevation else 0.0
        return riseOrSet(date, geoLocation, adjustZenith(zenith, elevation, date), isSunrise = false)
    }

    /** Halfway between sunrise and sunset, and `NaN` where there is none: this algorithm has no noon of its own. */
    override fun getUTCNoon(date: LocalDate, geoLocation: GeoLocation): Double {
        val sunrise = getUTCSunrise(date, geoLocation, GEOMETRIC_ZENITH, false)
        val sunset = getUTCSunset(date, geoLocation, GEOMETRIC_ZENITH, false)
        var noon = sunrise + ((sunset - sunrise) / 2)
        if (noon < sunrise) noon -= 12
        return wrap(noon, 24.0)
    }

    override fun getUTCMidnight(date: LocalDate, geoLocation: GeoLocation): Double = (getUTCNoon(date, geoLocation) + 12) % 24

    /** @throws UnsupportedOperationException always */
    override fun getTimeAtAzimuth(date: LocalDate, geoLocation: GeoLocation, azimuth: Double): Double = unsupported()

    /** @throws UnsupportedOperationException always */
    override fun getSolarElevation(instant: Instant, geoLocation: GeoLocation): Double = unsupported()

    /** @throws UnsupportedOperationException always */
    override fun getSolarAzimuth(instant: Instant, geoLocation: GeoLocation): Double = unsupported()

    private fun unsupported(): Nothing =
        throw UnsupportedOperationException("The SunTimesCalculator only calculates sunrise and sunset. Use the NOAACalculator instead.")

    private fun riseOrSet(date: LocalDate, geoLocation: GeoLocation, zenith: Double, isSunrise: Boolean): Double {
        val hoursFromMeridian = geoLocation.longitude / DEGREES_PER_HOUR
        val approximateDays = date.dayOfYear + (((if (isSunrise) 6.0 else 18.0) - hoursFromMeridian) / 24)

        val meanAnomaly = (0.9856 * approximateDays) - 3.289
        val trueLongitude = wrap(
            meanAnomaly + (1.916 * sinDegrees(meanAnomaly)) + (0.020 * sinDegrees(2 * meanAnomaly)) + 282.634, 360.0
        )

        var rightAscension = 360.0 / (2.0 * PI) * atan(0.91764 * tanDegrees(trueLongitude))
        rightAscension += floor(trueLongitude / 90.0) * 90.0 - floor(rightAscension / 90.0) * 90.0

        val sinDeclination = 0.39782 * sinDegrees(trueLongitude)
        val cosDeclination = cosDegrees(asinDegrees(sinDeclination))
        val cosHourAngle = (cosDegrees(zenith) - (sinDeclination * sinDegrees(geoLocation.latitude))) /
            (cosDeclination * cosDegrees(geoLocation.latitude))
        val hourAngle = if (isSunrise) 360.0 - acosDegrees(cosHourAngle) else acosDegrees(cosHourAngle)

        val localMeanTime = hourAngle / DEGREES_PER_HOUR + rightAscension / DEGREES_PER_HOUR - (0.06571 * approximateDays) - 6.622
        return wrap(localMeanTime - hoursFromMeridian, 24.0)
    }

    private companion object {
        const val DEGREES_PER_HOUR = 360.0 / 24.0
    }
}
