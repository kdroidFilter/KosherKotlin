package io.github.kdroidfilter.kosherkotlin.util

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.withSign
import kotlin.time.Instant

/**
 * The [Solar Position Algorithm](https://midcdmz.nrel.gov/spa/) of the National Renewable Energy Laboratory, by Reda and
 * Andreas, the most accurate of the calculators: ±0.0003° from the year -2000 to 6000. It is topocentric: it accounts for
 * the parallax, and for the [elevation][GeoLocation.elevation] of the observer in it.
 *
 * @author © Eliyahu Hershfeld 2026, for KosherJava
 */
class SPACalculator : AstronomicalCalculator() {

    override val calculatorName: String
        get() = "NREL Solar Position Algorithm"

    /** Whether to convert universal time to terrestrial time with ΔT, about 70 seconds today. On by default. */
    var isApplyDeltaT: Boolean = true
        set(value) {
            field = value
            settingsChanged()
        }

    /** The ΔT to use, in seconds, or `null` for an estimate from the date. Only used when [isApplyDeltaT] is on. */
    var deltaTOverride: Double? = null
        set(value) {
            field = value
            settingsChanged()
        }

    /** The atmospheric pressure in millibars, for the refraction of [getSolarElevation]. 1013.25 by default. */
    var pressure: Double = 1013.25
        set(value) {
            field = value
            settingsChanged()
        }

    /** The temperature in degrees Celsius, for the refraction of [getSolarElevation]. 10° by default. */
    var temperature: Double = 10.0
        set(value) {
            field = value
            settingsChanged()
        }

    override val isResultCacheable: Boolean get() = true

    override fun copy(): SPACalculator = copySettingsTo(SPACalculator()).also {
        it.isApplyDeltaT = isApplyDeltaT
        it.deltaTOverride = deltaTOverride
        it.pressure = pressure
        it.temperature = temperature
    }

    private fun settingsChanged() {
        lastNoon = null
        clearResultCache()
    }

    override fun getUTCSunrise(date: LocalDate, geoLocation: GeoLocation, zenith: Double, adjustForElevation: Boolean): Double {
        val elevation = if (adjustForElevation) geoLocation.sunriseElevation else 0.0
        return riseOrSet(date, geoLocation, adjustZenith(zenith, elevation, date), isSunrise = true)
    }

    override fun getUTCSunset(date: LocalDate, geoLocation: GeoLocation, zenith: Double, adjustForElevation: Boolean): Double {
        val elevation = if (adjustForElevation) geoLocation.sunsetElevation else 0.0
        return riseOrSet(date, geoLocation, adjustZenith(zenith, elevation, date), isSunrise = false)
    }

    override fun getUTCNoon(date: LocalDate, geoLocation: GeoLocation): Double =
        wrap(transitMinutes(julianDay(date), geoLocation.longitude, isNoon = true) / 60, 24.0)

    override fun getUTCMidnight(date: LocalDate, geoLocation: GeoLocation): Double =
        wrap(transitMinutes(julianDay(date), geoLocation.longitude, isNoon = false) / 60, 24.0)

    override fun getTimeAtAzimuth(date: LocalDate, geoLocation: GeoLocation, azimuth: Double): Double {
        val julianDay = julianDay(date)
        return timeAtAzimuth(geoLocation, azimuth, iterations = 4) {
            val sun = sunAt(julianDay + it)
            SunCoordinates(equationOfTime(sun), sun.declination)
        }
    }

    override fun getSolarElevation(instant: Instant, geoLocation: GeoLocation): Double {
        val sun = sunAt(julianDayAndFraction(instant) { julianDay, fraction -> julianDay + fraction })
        val elevation = Observer(geoLocation).trueElevation(sun)
        return elevation + refractionCorrection(elevation)
    }

    override fun getSolarAzimuth(instant: Instant, geoLocation: GeoLocation): Double {
        val sun = sunAt(julianDayAndFraction(instant) { julianDay, fraction -> julianDay + fraction })
        return Observer(geoLocation).azimuth(sun)
    }

    // --- The position of the sun ---

    /** The sun at one moment: apparent geocentric coordinates, in degrees, and the [distance][radius] in AU. */
    private class Sun(
        val rightAscension: Double,
        val declination: Double,
        val siderealTime: Double,
        val radius: Double,
        /** The equation of the equinoxes: the nutation in longitude, along the equator. */
        val nutationOfEquinox: Double,
        /** Julian millennia of ephemeris time. */
        val millennia: Double,
    )

    /**
     * The sun at a Julian day of universal time.
     *
     * @param interpolate takes the slow part, the series of the heliocentric position and of the nutation, from the
     * [SeriesWindow] of the day rather than from the exact sums.
     */
    private fun sunAt(julianDay: Double, interpolate: Boolean = false): Sun {
        val ephemerisDay = julianDay + deltaT(julianDay) / 86400.0
        val jce = (ephemerisDay - JULIAN_DAY_JAN_1_2000) / JULIAN_DAYS_PER_CENTURY
        val jc = (julianDay - JULIAN_DAY_JAN_1_2000) / JULIAN_DAYS_PER_CENTURY
        val jme = jce / 10.0

        val series = if (interpolate) windowOf(ephemerisDay).at(ephemerisDay) else exactSeries(jce)
        val theta = (series[EARTH_LONGITUDE] + 180.0) % 360.0
        val beta = -series[EARTH_LATITUDE]
        val radius = series[EARTH_RADIUS]
        val nutationInLongitude = series[NUTATION_IN_LONGITUDE]

        val epsilon = meanObliquity(jme) + series[NUTATION_IN_OBLIQUITY]
        val sinEpsilon = sinDegrees(epsilon)
        val cosEpsilon = cosDegrees(epsilon)
        val aberration = -20.4898 / (3600.0 * radius)
        val lambda = theta + nutationInLongitude + aberration
        val sinLambda = sinDegrees(lambda)

        val meanSiderealTime = wrap(
            280.46061837 + 360.98564736629 * (julianDay - JULIAN_DAY_JAN_1_2000) + 0.000387933 * jc * jc -
                jc * jc * jc / 38710000.0,
            360.0,
        )
        val nutationOfEquinox = nutationInLongitude * cosEpsilon
        val rightAscension = wrap(
            toDegrees(atan2(sinLambda * cosEpsilon - tanDegrees(beta) * sinEpsilon, cosDegrees(lambda))), 360.0
        )
        val declination = asinDegrees(sinDegrees(beta) * cosEpsilon + cosDegrees(beta) * sinEpsilon * sinLambda)
        return Sun(rightAscension, declination, meanSiderealTime + nutationOfEquinox, radius, nutationOfEquinox, jme)
    }

    /** The equation of time in minutes. */
    private fun equationOfTime(sun: Sun): Double {
        val degrees = meanLongitude(sun.millennia) - 0.0057183 - sun.rightAscension + sun.nutationOfEquinox
        return (wrap(degrees + 180, 360.0) - 180) * 4.0
    }

    private class DeltaT(val epochDay: Int, val seconds: Double)

    private var lastDeltaT: DeltaT? = null

    private fun deltaT(julianDay: Double): Double {
        if (!isApplyDeltaT) return 0.0
        deltaTOverride?.let { return it }
        val epochDay = floor(julianDay - 2440587.5).toInt()
        lastDeltaT?.let { if (it.epochDay == epochDay) return it.seconds }
        val date = LocalDate.fromEpochDays(epochDay)
        val seconds = estimateDeltaT(date.year + (date.month.number - 0.5) / 12)
        lastDeltaT = DeltaT(epochDay, seconds)
        return seconds
    }

    /**
     * The series of one day of ephemeris time, from 0:00, evaluated exactly at five moments of it and interpolated in
     * between. The error is under a millisecond, which [isAcceptable] verifies for each result.
     */
    private class SeriesWindow(val start: Double) {
        private val nodes = Array(NODES) { exactSeries((start + it.toDouble() / (NODES - 1) - JULIAN_DAY_JAN_1_2000) / JULIAN_DAYS_PER_CENTURY) }

        fun at(ephemerisDay: Double): DoubleArray {
            val x = (ephemerisDay - start) * (NODES - 1)
            val result = DoubleArray(5)
            for (i in 0 until NODES) {
                var weight = 1.0
                for (j in 0 until NODES) if (j != i) weight *= (x - j) / (i - j)
                val node = nodes[i]
                for (c in 0 until 5) result[c] += weight * node[c]
            }
            return result
        }
    }

    private var seriesWindows: Array<SeriesWindow> = emptyArray()

    private fun windowOf(ephemerisDay: Double): SeriesWindow {
        val start = floor(ephemerisDay - 0.5) + 0.5
        val windows = seriesWindows
        for (window in windows) if (window.start == start) return window
        val window = SeriesWindow(start)
        seriesWindows = Array(min(windows.size + 1, WINDOWS)) { if (it == 0) window else windows[it - 1] }
        return window
    }

    /** The place the sun is seen from, for the correction of the parallax. */
    private class Observer(geoLocation: GeoLocation) {
        private val latitude = geoLocation.latitude
        private val longitude = geoLocation.longitude
        private val sinLatitude = sinDegrees(latitude)
        private val cosLatitude = cosDegrees(latitude)
        private val x: Double
        private val y: Double

        init {
            val u = atan(0.99664719 * tanDegrees(latitude))
            x = cos(u) + (geoLocation.elevation / 6378140.0) * cosLatitude
            y = 0.99664719 * sin(u) + (geoLocation.elevation / 6378140.0) * sinLatitude
        }

        /** The elevation of the center of the sun, without refraction. */
        fun trueElevation(sun: Sun): Double = topocentric(sun) { declination, hourAngle ->
            asinDegrees(sinLatitude * sinDegrees(declination) + cosLatitude * cosDegrees(declination) * cosDegrees(hourAngle))
        }

        fun azimuth(sun: Sun): Double = topocentric(sun) { declination, hourAngle ->
            val fromSouth = toDegrees(
                atan2(sinDegrees(hourAngle), cosDegrees(hourAngle) * sinLatitude - tanDegrees(declination) * cosLatitude)
            )
            ((fromSouth + 180.0) % 360.0 + 360) % 360
        }

        private inline fun topocentric(sun: Sun, block: (declination: Double, hourAngle: Double) -> Double): Double {
            val hourAngle = ((sun.siderealTime + longitude - sun.rightAscension) % 360.0 + 360) % 360
            val sinParallax = sinDegrees(8.794 / (3600.0 * sun.radius))
            val denominator = cosDegrees(sun.declination) - x * sinParallax * cosDegrees(hourAngle)
            val deltaAlpha = toDegrees(atan2(-x * sinParallax * sinDegrees(hourAngle), denominator))
            val declination = toDegrees(
                atan2((sinDegrees(sun.declination) - y * sinParallax) * cosDegrees(deltaAlpha), denominator)
            )
            return block(declination, hourAngle - deltaAlpha)
        }
    }

    private fun refractionCorrection(trueElevation: Double): Double {
        if (trueElevation < -1.0 * (solarRadius + refraction)) return 0.0 // fully below the horizon
        return (pressure / 1010.0) * (283.0 / (273.0 + temperature)) * 1.02 /
            (60.0 * tanDegrees(trueElevation + 10.3 / (trueElevation + 5.11)))
    }

    // --- Noon and midnight ---

    /** The minutes from 0:00 UTC to solar noon, or to the solar midnight after it. */
    private fun transitMinutes(julianDay: Double, longitude: Double, isNoon: Boolean): Double {
        val target = if (isNoon) 0.0 else 180.0
        var day = (if (isNoon) 0.5 else 1.0) - longitude / 360.0
        repeat(3) {
            val sun = sunAt(julianDay + day)
            val hourAngle = ((sun.siderealTime + longitude - sun.rightAscension - target) % 360 + 540) % 360 - 180
            day -= hourAngle / 360.0
        }
        return day * 1440.0
    }

    /** What every zenith of a day starts from. */
    private class Noon(val julianDay: Double, val longitude: Double, val declination: Double, val equationOfTime: Double)

    private var lastNoon: Noon? = null

    private fun noonOf(julianDay: Double, longitude: Double): Noon {
        lastNoon?.let { if (it.julianDay == julianDay && it.longitude == longitude) return it }
        val sun = sunAt(julianDay + transitMinutes(julianDay, longitude, isNoon = true) / 1440.0)
        return Noon(julianDay, longitude, sun.declination, equationOfTime(sun)).also { lastNoon = it }
    }

    // --- Sunrise and sunset ---

    private fun riseOrSet(date: LocalDate, geoLocation: GeoLocation, zenith: Double, isSunrise: Boolean): Double {
        if (!zenith.isFinite()) return Double.NaN
        return wrap(RiseSet(julianDay(date), geoLocation, zenith, isSunrise).solve() / 60, 24.0)
    }

    /** The search of the moment at which the sun crosses [zenith]. Times are in minutes from 0:00 UTC of [julianDay]. */
    private inner class RiseSet(
        private val julianDay: Double,
        private val geoLocation: GeoLocation,
        private val zenith: Double,
        private val isSunrise: Boolean,
    ) {
        private val observer = Observer(geoLocation)

        /** The half day around sunrise or sunset, on which the result has to be, starts at this hour. */
        private val startHours = (if (isSunrise) -6.0 else 6.0) - geoLocation.longitude / 15.0

        private fun isInWindow(minutes: Double): Boolean {
            val start = startHours * 60.0
            val end = (startHours + 24.0) * 60.0
            return if (isSunrise) minutes > start && minutes <= end else minutes >= start && minutes < end
        }

        /** How far below [zenith] the sun is, in degrees. */
        private fun residual(minutes: Double, interpolate: Boolean): Double =
            90.0 - observer.trueElevation(sunAt(julianDay + minutes / 1440.0, interpolate)) - zenith

        fun solve(): Double {
            val west = -geoLocation.longitude
            val latitude = geoLocation.latitude
            val noon = noonOf(julianDay, geoLocation.longitude)
            val cosHourAngle = (cosDegrees(zenith) - sinDegrees(latitude) * sinDegrees(noon.declination)) /
                (cosDegrees(latitude) * cosDegrees(noon.declination))
            // No event with the sun of noon: only the exact search can tell.
            if (cosHourAngle < -1.0 || cosHourAngle > 1.0) return bracket()
            val hourAngle = acosDegrees(cosHourAngle)
            val guess = 720 + 4 * (west - (if (isSunrise) hourAngle else -hourAngle)) - noon.equationOfTime

            val fast = interpolatedSecant(guess)
            if (!fast.isNaN()) return fast
            val exact = exactSecant(guess)
            if (!exact.isNaN()) return exact
            return bracket()
        }

        /** The secant method on the interpolated series, its result checked against the exact one. `NaN` if it is not good. */
        private fun interpolatedSecant(guess: Double): Double {
            var t0 = guess
            var t1 = guess + 0.5
            var f0 = residual(t0, true)
            var f1 = residual(t1, true)
            var minSlope = Double.MAX_VALUE
            var lastSlope = (f1 - f0) / (t1 - t0)
            var i = 0
            while (i++ < 12 && abs(f1) > 1e-9) {
                val difference = f1 - f0
                if (difference == 0.0) break
                lastSlope = difference / (t1 - t0)
                minSlope = min(minSlope, abs(lastSlope))
                val t2 = t1 - f1 * (t1 - t0) / difference
                t0 = t1
                f0 = f1
                t1 = t2
                f1 = residual(t1, true)
            }
            val converged = abs(f1) <= 1e-6 && min(minSlope, abs(lastSlope)) >= GUARD_MIN_SLOPE
            return if (converged && isInWindow(t1) && isAcceptable(t1, lastSlope)) t1 else Double.NaN
        }

        private fun isAcceptable(minutes: Double, slope: Double): Boolean =
            minutes.isFinite() && abs(residual(minutes, false) / slope) <= GUARD_TOLERANCE_MINUTES

        /** The same on the exact series. `NaN` if the sun grazes the zenith, or if it does not converge. */
        private fun exactSecant(guess: Double): Double {
            var t0 = guess
            var t1 = guess + 0.5
            var f0 = residual(t0, false)
            var f1 = residual(t1, false)
            var minSlope = abs((f1 - f0) / (t1 - t0))
            var i = 0
            while (i++ < 12 && abs(f1) > 1e-9) {
                val difference = f1 - f0
                if (difference == 0.0) break
                minSlope = min(minSlope, abs(difference / (t1 - t0)))
                val t2 = t1 - f1 * (t1 - t0) / difference
                t0 = t1
                f0 = f1
                t1 = t2
                f1 = residual(t1, false)
            }
            return if (isInWindow(t1) && abs(f1) <= MAX_ZENITH_RESIDUAL && minSlope >= GRAZING_MIN_SLOPE) t1 else Double.NaN
        }

        /** The exact search over the whole window, for the days on which the sun barely reaches the zenith, or does not. */
        private fun bracket(): Double {
            val hours = ((startHours + 24.0) * 60.0 - startHours * 60.0) / 60.0
            val start = startHours * 60.0 / 60.0
            val direction = if (isSunrise) 1.0 else -1.0
            val horizon = sinDegrees(90.0 - zenith)
            val curvature = 0.1 * abs(cosDegrees(geoLocation.latitude)) + 0.0001
            val search = CrossingSearch(curvature) { t ->
                direction * (sinDegrees(observer.trueElevation(sunAt(julianDay + (start + t) / 24.0))) - horizon)
            }
            val b = search.value(hours)
            var crossing = search.find(0.0, hours, search.value(0.0), b)
            if (crossing.isNaN() && b == 0.0 &&
                search.value(max(0.0, hours - TIME_TOLERANCE)) < 0.0 && search.value(hours + TIME_TOLERANCE) > 0.0
            ) crossing = hours
            return if (crossing.isNaN()) Double.NaN else (start + crossing) * 60.0
        }
    }

    /**
     * Finds the first crossing of zero, upward, of a function whose second derivative is bounded by [curvature]. The bound
     * proves the intervals without a crossing, so that none is missed however short the time the sun spends beyond it.
     */
    private class CrossingSearch(private val curvature: Double, private val function: (Double) -> Double) {
        fun value(time: Double): Double = function(time)

        fun find(start: Double, end: Double, a: Double, b: Double): Double {
            if (a.isNaN() || b.isNaN()) return Double.NaN
            val width = end - start
            val slope = (b - a) / width
            val slopeError = curvature * width / 2.0 + 2.0 * ROUNDING_ERROR / width
            if (slope + slopeError <= 0.0 ||
                ((a > 0.0) == (b > 0.0) && min(abs(a), abs(b)) > curvature * width * width / 8.0 + ROUNDING_ERROR)
            ) return Double.NaN
            if (a < 0.0 && b >= 0.0 && slope > slopeError) return refine(start, end, a, b)
            if (width <= TIME_TOLERANCE) return if (a < 0.0 && b > 0.0) end else Double.NaN
            var middle = start + width / 2.0
            var m = value(middle)
            if (m == 0.0 && (a != 0.0 || b != 0.0)) {
                middle += min(TIME_TOLERANCE, width / 4.0)
                m = value(middle)
            }
            val left = find(start, middle, a, m)
            return if (left.isNaN()) find(middle, end, m, b) else left
        }

        /** The ITP method, on an interval with a single crossing. */
        private fun refine(from: Double, to: Double, valueAtStart: Double, valueAtEnd: Double): Double {
            var start = from
            var end = to
            var a = valueAtStart
            var b = valueAtEnd
            val scale = 0.2 / (end - start)
            var maxWidth = TIME_TOLERANCE
            while (maxWidth < end - start) maxWidth *= 2.0
            while (end - start > TIME_TOLERANCE) {
                val width = end - start
                val middle = start + width / 2.0
                val interpolated = if (a == b) middle else start - a * width / (b - a)
                val towardsMiddle = middle - interpolated
                val truncated = interpolated + min(scale * width * width, abs(towardsMiddle)).withSign(towardsMiddle)
                val radius = max(0.0, maxWidth - width / 2.0)
                val trial = middle + max(-radius, min(radius, truncated - middle))
                val value = value(trial)
                if (value > 0.0) {
                    end = trial
                    b = value
                } else {
                    start = trial
                    a = value
                }
                maxWidth /= 2.0
            }
            return end
        }
    }

    override fun equals(other: Any?): Boolean = super.equals(other) && other is SPACalculator &&
        isApplyDeltaT == other.isApplyDeltaT && deltaTOverride == other.deltaTOverride &&
        pressure == other.pressure && temperature == other.temperature

    override fun hashCode(): Int {
        var result = super.hashCode()
        result = 31 * result + isApplyDeltaT.hashCode()
        result = 31 * result + deltaTOverride.hashCode()
        result = 31 * result + pressure.hashCode()
        return 31 * result + temperature.hashCode()
    }

    private companion object {
        const val NODES = 5
        const val WINDOWS = 4

        const val EARTH_LONGITUDE = 0
        const val EARTH_LATITUDE = 1
        const val EARTH_RADIUS = 2
        const val NUTATION_IN_LONGITUDE = 3
        const val NUTATION_IN_OBLIQUITY = 4

        const val GUARD_MIN_SLOPE = 0.02
        const val GUARD_TOLERANCE_MINUTES = 0.5 / 60000.0
        const val MAX_ZENITH_RESIDUAL = 1e-4
        const val GRAZING_MIN_SLOPE = 0.02

        /** A millisecond, in hours. */
        const val TIME_TOLERANCE = 1.0 / 3600.0 / 1000.0
        const val ROUNDING_ERROR = 1e-8

        /** The heliocentric position of the earth and the nutation at [jce] Julian centuries of ephemeris time. */
        fun exactSeries(jce: Double): DoubleArray {
            val jme = jce / 10.0
            val result = DoubleArray(5)
            result[EARTH_LONGITUDE] = toDegrees(sumSeries(Vsop87.EARTH_L, jme))
            result[EARTH_LATITUDE] = toDegrees(sumSeries(Vsop87.EARTH_B, jme))
            result[EARTH_RADIUS] = sumSeries(Vsop87.EARTH_R, jme)

            val arguments = Nutation1980.ARGUMENTS
            val x = DoubleArray(5) {
                val i = it * 4
                arguments[i] + jce * (arguments[i + 1] + jce * (arguments[i + 2] + jce * arguments[i + 3]))
            }
            val multipliers = Nutation1980.MULTIPLIERS
            val coefficients = Nutation1980.COEFFICIENTS
            var deltaPsi = 0.0
            var deltaEpsilon = 0.0
            var m = 0
            var c = 0
            while (c < coefficients.size) {
                val sum = toRadians(
                    x[0] * multipliers[m] + x[1] * multipliers[m + 1] + x[2] * multipliers[m + 2] +
                        x[3] * multipliers[m + 3] + x[4] * multipliers[m + 4]
                )
                deltaPsi += (coefficients[c] + coefficients[c + 1] * jce) * sin(sum)
                // Half of the terms have no part in the obliquity
                if (coefficients[c + 2] != 0.0) deltaEpsilon += (coefficients[c + 2] + coefficients[c + 3] * jce) * cos(sum)
                m += 5
                c += 4
            }
            result[NUTATION_IN_LONGITUDE] = deltaPsi / 36_000_000
            result[NUTATION_IN_OBLIQUITY] = deltaEpsilon / 36_000_000
            return result
        }

        fun meanObliquity(jme: Double): Double {
            val u = jme / 10.0
            val seconds = 84381.448 + u * (-4680.93 + u * (-1.55 + u * (1999.25 + u * (-51.38 + u * (-249.67 + u * (-39.05 +
                u * (7.12 + u * (27.87 + u * (5.79 + u * 2.45)))))))))
            return seconds / 3600.0
        }

        /** ΔT in seconds, after Espenak and Meeus, and after the observations for the recent years. */
        fun estimateDeltaT(year: Double): Double = when {
            year < -500 -> polynomial((year - 1820) / 100.0, -20.0, 0.0, 32.0)
            year < 500 -> polynomial(
                year / 100.0, 10583.6, -1014.41, 33.78311, -5.952053, -0.1798452, 0.022174192, 0.0090316521
            )
            year < 1600 -> polynomial(
                (year - 1000) / 100.0, 1574.2, -556.01, 71.23472, 0.319781, -0.8503463, -0.005050998, 0.0083572073
            )
            year < 1700 -> polynomial(year - 1600, 120.0, -0.9808, -0.01532, 1.0 / 7129)
            year < 1800 -> polynomial(year - 1700, 8.83, 0.1603, -0.0059285, 0.00013336, -1.0 / 1174000)
            year < 1860 -> polynomial(
                year - 1800, 13.72, -0.332447, 0.0068612, 0.0041116, -0.00037436, 0.0000121272, -0.0000001699, 0.000000000875
            )
            year < 1900 -> polynomial(year - 1860, 7.62, 0.5737, -0.251754, 0.01680668, -0.0004473624, 1.0 / 233174)
            year < 1920 -> polynomial(year - 1900, -2.79, 1.494119, -0.0598939, 0.0061966, -0.000197)
            year < 1941 -> polynomial(year - 1920, 21.20, 0.84493, -0.076100, 0.0020936)
            year < 1961 -> polynomial(year - 1950, 29.07, 0.407, -1.0 / 233, 1.0 / 2547)
            year < 1986 -> polynomial(year - 1975, 45.45, 1.067, -1.0 / 260, -1.0 / 718)
            year < 2005 -> polynomial(year - 2000, 63.86, 0.3345, -0.060374, 0.0017275, 0.000651814, 0.00002373599)
            year < 2015 -> polynomial(year - 2005, 64.69, 0.2930)
            year < 2026.5 -> polynomial(
                year - 2015, 67.62, 0.2930, 0.08753166427153103, -0.020049795884351372, 0.0009758496126416308
            )
            else -> polynomial(year - 2026.5, 69.14, 0.28805287963416737, 0.0057380400318460655)
        }

        fun polynomial(x: Double, vararg coefficients: Double): Double {
            var sum = 0.0
            for (i in coefficients.indices.reversed()) sum = x * sum + coefficients[i]
            return sum
        }
    }
}

@Deprecated("Renamed as in KosherJava", ReplaceWith("SPACalculator", "io.github.kdroidfilter.kosherkotlin.util.SPACalculator"))
typealias SpaCalculator = SPACalculator
