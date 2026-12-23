/*
 * Zmanim Java API
 * Copyright (C) 2004-2026 Eliyahu Hershfeld
 *
 * This library is free software; you can redistribute it and/or modify it under the terms of the GNU Lesser General
 * Public License as published by the Free Software Foundation; either version 2.1 of the License, or (at your option)
 * any later version.
 *
 * This library is distributed in the hope that it will be useful,but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See the GNU Lesser General Public License for more
 * details.
 * You should have received a copy of the GNU Lesser General Public License along with this library; if not, write to
 * the Free Software Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA 02110-1301 USA,
 * or connect to: https://www.gnu.org/licenses/old-licenses/lgpl-2.1.html
 */
package io.github.kdroidfilter.kosherkotlin

import io.github.kdroidfilter.kosherkotlin.util.AstronomicalCalculator
import io.github.kdroidfilter.kosherkotlin.util.GeoLocation
import io.github.kdroidfilter.kosherkotlin.util.SolarEvent
import io.github.kdroidfilter.kosherkotlin.util.toEpochDay
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.todayIn
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.truncate
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Instant

/**
 * A calendar that calculates astronomical times such as [sunrise], [sunset] and twilight, at a [geoLocation] and on a
 * [localDate]. The calculations are those of the [astronomicalCalculator], which can be replaced: the util package has
 * several.
 *
 * **Note:** near the poles, there are days on which the sun does not rise or does not set, and more of them on which it
 * does not reach a given twilight. This is not an error, but an expected condition: the times of such a day are `null`.
 *
 * ```
 * val location = GeoLocation("Lakewood, NJ", 40.0721, -74.2400, 15.0, TimeZone.of("America/New_York"))
 * val calendar = AstronomicalCalendar(location, LocalDate(2027, 2, 8))
 * val sunrise: Instant? = calendar.sunrise
 * ```
 *
 * @property geoLocation the location to calculate for
 * @author © Eliyahu Hershfeld 2004 - 2026
 */
open class AstronomicalCalendar(
    var geoLocation: GeoLocation = GeoLocation(),
    localDate: LocalDate = Clock.System.todayIn(geoLocation.timeZone),
) {
    /** The date to calculate for, at the location. */
    open var localDate: LocalDate = localDate

    /** The date to calculate for, as the start of its day. The time of a date set here is ignored, as it always was. */
    @Deprecated("The calculations only depend on the date", ReplaceWith("localDate"))
    var localDateTime: LocalDateTime
        get() = LocalDateTime(localDate, MIDNIGHT)
        set(value) {
            localDate = value.date
        }

    /** The calculator of the solar times. The default is the [NOAACalculator][io.github.kdroidfilter.kosherkotlin.util.NOAACalculator]. */
    var astronomicalCalculator: AstronomicalCalculator = AstronomicalCalculator.default

    /**
     * Sunrise, adjusted for the [elevation][GeoLocation.elevation] of the location: the upper limb of the sun appears on
     * the horizon, with the center of the sun at a zenith of 90° and about 50 arc minutes.
     *
     * @see seaLevelSunrise
     */
    val sunrise: Instant? get() = instantFromTime(getUTCSunrise(GEOMETRIC_ZENITH), SolarEvent.SUNRISE)

    /** [Sunrise][sunrise] without an adjustment for the elevation, the base of the *shaos zmaniyos* unless told otherwise. */
    val seaLevelSunrise: Instant? get() = seaLevelSunriseOn(localDate)

    /** The beginning of [civil twilight](https://en.wikipedia.org/wiki/Twilight#Civil_twilight), at a [zenith][CIVIL_ZENITH] of 96°. */
    val beginCivilTwilight: Instant? get() = getSunriseOffsetByDegrees(CIVIL_ZENITH)

    /** The beginning of [nautical twilight](https://en.wikipedia.org/wiki/Twilight#Nautical_twilight), at a [zenith][NAUTICAL_ZENITH] of 102°. */
    val beginNauticalTwilight: Instant? get() = getSunriseOffsetByDegrees(NAUTICAL_ZENITH)

    /** The beginning of [astronomical twilight](https://en.wikipedia.org/wiki/Twilight#Astronomical_twilight), at a [zenith][ASTRONOMICAL_ZENITH] of 108°. */
    val beginAstronomicalTwilight: Instant? get() = getSunriseOffsetByDegrees(ASTRONOMICAL_ZENITH)

    /** Sunset, adjusted for the [elevation][GeoLocation.elevation] of the location. See [sunrise]. */
    val sunset: Instant? get() = instantFromTime(getUTCSunset(GEOMETRIC_ZENITH), SolarEvent.SUNSET)

    /** [Sunset][sunset] without an adjustment for the elevation. */
    val seaLevelSunset: Instant? get() = instantFromTime(getUTCSeaLevelSunset(GEOMETRIC_ZENITH), SolarEvent.SUNSET)

    /** The end of civil twilight, at a [zenith][CIVIL_ZENITH] of 96°. */
    val endCivilTwilight: Instant? get() = getSunsetOffsetByDegrees(CIVIL_ZENITH)

    /** The end of nautical twilight, at a [zenith][NAUTICAL_ZENITH] of 102°. */
    val endNauticalTwilight: Instant? get() = getSunsetOffsetByDegrees(NAUTICAL_ZENITH)

    /** The end of astronomical twilight, at a [zenith][ASTRONOMICAL_ZENITH] of 108°. */
    val endAstronomicalTwilight: Instant? get() = getSunsetOffsetByDegrees(ASTRONOMICAL_ZENITH)

    /**
     * The time before sunrise at which the center of the sun is at [offsetZenith]. A zenith of 14° below the horizon is
     * [GEOMETRIC_ZENITH] + 14. It is the geometric position of the sun: neither its radius nor the refraction count.
     */
    fun getSunriseOffsetByDegrees(offsetZenith: Double): Instant? =
        instantFromTime(getUTCSunrise(offsetZenith), SolarEvent.SUNRISE)

    /** The time after sunset at which the center of the sun is at [offsetZenith]. See [getSunriseOffsetByDegrees]. */
    fun getSunsetOffsetByDegrees(offsetZenith: Double): Instant? =
        instantFromTime(getUTCSunset(offsetZenith), SolarEvent.SUNSET)

    /**
     * The time before sunrise at which the sun is [degrees] below its position at [seaLevelSunrise], rather than below the
     * geometric horizon as in [getSunriseOffsetByDegrees]. 0° is sea level sunrise.
     */
    fun getSunriseOffsetByDegreesBelowHorizon(degrees: Double): Instant? =
        getSunriseOffsetByDegrees(astronomicalCalculator.horizonZenith(adjustedLocalDate) + degrees)

    /** The time after sunset at which the sun is [degrees] below its position at [seaLevelSunset]. */
    fun getSunsetOffsetByDegreesBelowHorizon(degrees: Double): Instant? =
        getSunsetOffsetByDegrees(astronomicalCalculator.horizonZenith(adjustedLocalDate) + degrees)

    /** The UTC hour, as a fraction, of the sunrise through [zenith], or `NaN`. Adjusted for the elevation at a zenith of 90°. */
    fun getUTCSunrise(zenith: Double): Double =
        astronomicalCalculator.getCachedUTCSunrise(adjustedLocalDate, geoLocation, zenith, true)

    /** The UTC hour, as a fraction, of the sunrise through [zenith], or `NaN`. Never adjusted for the elevation. */
    fun getUTCSeaLevelSunrise(zenith: Double): Double =
        astronomicalCalculator.getCachedUTCSunrise(adjustedLocalDate, geoLocation, zenith, false)

    /** The UTC hour, as a fraction, of the sunset through [zenith], or `NaN`. Adjusted for the elevation at a zenith of 90°. */
    fun getUTCSunset(zenith: Double): Double =
        astronomicalCalculator.getCachedUTCSunset(adjustedLocalDate, geoLocation, zenith, true)

    /** The UTC hour, as a fraction, of the sunset through [zenith], or `NaN`. Never adjusted for the elevation. */
    fun getUTCSeaLevelSunset(zenith: Double): Double =
        astronomicalCalculator.getCachedUTCSunset(adjustedLocalDate, geoLocation, zenith, false)

    /** A twelfth of the day from [seaLevelSunrise] to [seaLevelSunset], or `null` if one of them does not occur. */
    val temporalHour: Duration? get() = getTemporalHour(seaLevelSunrise, seaLevelSunset)

    /** A twelfth of the time from [startOfDay] to [endOfDay], or `null` if one of them is. */
    fun getTemporalHour(startOfDay: Instant?, endOfDay: Instant?): Duration? =
        if (startOfDay == null || endOfDay == null) null else (endOfDay - startOfDay) / 12

    /** Solar noon, when the sun transits the meridian of the location. It differs by a few seconds from [half the day][getSunTransit]. */
    val sunTransit: Instant?
        get() = instantFromTime(astronomicalCalculator.getCachedUTCNoon(adjustedLocalDate, geoLocation), SolarEvent.NOON)

    /** Solar midnight, the lower transit of the sun, at the end of [localDate]: usually after 12:00 AM. */
    val solarMidnight: Instant?
        get() = instantFromTime(astronomicalCalculator.getCachedUTCMidnight(adjustedLocalDate, geoLocation), SolarEvent.MIDNIGHT)

    /** The time halfway between [startOfDay] and [endOfDay], or `null` if one of them is. */
    fun getSunTransit(startOfDay: Instant?, endOfDay: Instant?): Instant? {
        val temporalHour = getTemporalHour(startOfDay, endOfDay) ?: return null
        return getTimeOffset(startOfDay, temporalHour * 6)
    }

    /**
     * The time at which the sun is due east, for an [azimuth] of 90°, or due west, for 270°, or `null` if it never is, as
     * in winter out of the tropics.
     *
     * @throws IllegalArgumentException for any other azimuth.
     */
    fun getTimeAtAzimuth90Or270(azimuth: Double): Instant? = instantFromTime(
        astronomicalCalculator.getTimeAtAzimuth(adjustedLocalDate, geoLocation, azimuth),
        if (azimuth == 90.0) SolarEvent.SUNRISE else SolarEvent.SUNSET,
    )

    /** [seaLevelSunrise] on another [date]. */
    internal fun seaLevelSunriseOn(date: LocalDate): Instant? {
        val adjusted = adjust(date)
        return instantFromTime(
            astronomicalCalculator.getCachedUTCSunrise(adjusted, geoLocation, GEOMETRIC_ZENITH, false), SolarEvent.SUNRISE, adjusted
        )
    }

    /**
     * The instant of [time], the UTC hour of [event], or `null` for a `NaN`. A UTC hour does not say on which day it is:
     * the local time at which the event is expected does.
     */
    private fun instantFromTime(time: Double, event: SolarEvent, date: LocalDate = adjustedLocalDate): Instant? {
        if (time.isNaN()) return null
        val localHours = geoLocation.longitude / 15 + time
        val days = when (event) {
            SolarEvent.SUNRISE -> if (localHours > 18) -1 else if (localHours <= -6) 1 else 0
            SolarEvent.SUNSET -> if (localHours < 6) 1 else if (localHours >= 30) -1 else 0
            SolarEvent.MIDNIGHT -> if (localHours < 12) 1 else 0
            SolarEvent.NOON -> if (localHours < 0) 1 else if (localHours > 24) -1 else 0
        }
        // A day of nanoseconds is exact in a Double, which JavaScript handles far faster than a Long.
        val nanos = floor(time * NANOS_PER_HOUR + 0.5)
        val seconds = floor(nanos / 1e9)
        return Instant.fromEpochSeconds(
            ((date.toEpochDay() + days) * 86400.0 + seconds).toLong(), (nanos - seconds * 1e9).toInt()
        )
    }

    /**
     * How many degrees below the horizon the sun is, [minutes] before [seaLevelSunrise], to 0.0001°. A negative number of
     * minutes is after sunrise, and gives negative degrees. `NaN` if the sun does not rise, or beyond 30°.
     */
    @Deprecated("Slow, and only meant for research. Use getSolarElevation of the calculator instead")
    fun getSunriseSolarDipFromOffset(minutes: Double): Double =
        solarDipFromOffset(minutes, seaLevelSunrise, -1.0, ::getUncachedSunrise)

    /** How many degrees below the horizon the sun is, [minutes] after [seaLevelSunset]. See [getSunriseSolarDipFromOffset]. */
    @Deprecated("Slow, and only meant for research. Use getSolarElevation of the calculator instead")
    fun getSunsetSolarDipFromOffset(minutes: Double): Double =
        solarDipFromOffset(minutes, seaLevelSunset, 1.0, ::getUncachedSunset)

    // The search goes through hundreds of zeniths, that would only evict the useful ones from the cache.
    private fun getUncachedSunrise(zenith: Double): Instant? =
        instantFromTime(astronomicalCalculator.getUTCSunrise(adjustedLocalDate, geoLocation, zenith, true), SolarEvent.SUNRISE)

    private fun getUncachedSunset(zenith: Double): Instant? =
        instantFromTime(astronomicalCalculator.getUTCSunset(adjustedLocalDate, geoLocation, zenith, true), SolarEvent.SUNSET)

    /**
     * The first multiple of 0.0001° at or past the time [minutes] away from [horizon], in the [direction] of the night.
     * The degrees are summed one step at a time, as in KosherJava, to round like it, but the time is only calculated every
     * [DIP_STRIDE] steps, then on the steps of the stride that goes past.
     */
    private fun solarDipFromOffset(minutes: Double, horizon: Instant?, direction: Double, timeAt: (Double) -> Instant?): Double {
        if (minutes == 0.0) return 0.0
        if (minutes.isNaN() || horizon == null) return Double.NaN
        val target = (horizon + truncate(direction * minutes * NANOS_PER_MINUTE).toLong().nanoseconds).toEpochMilliseconds()
        val step = if (minutes > 0.0) DIP_STEP else -DIP_STEP
        val isForward = (direction > 0) == (minutes > 0.0)

        // Whether the search ends at these degrees: at the target, or with a NaN
        fun isPast(degrees: Double): Boolean {
            val time = timeAt(GEOMETRIC_ZENITH + degrees)?.toEpochMilliseconds() ?: return true
            return abs(degrees) > MAX_DIP || if (isForward) time >= target else time <= target
        }

        val stride = DoubleArray(DIP_STRIDE)
        var degrees = 0.0
        while (true) {
            for (i in 0 until DIP_STRIDE) {
                degrees += step
                stride[i] = degrees
            }
            if (!isPast(degrees)) continue
            var low = 0
            var high = DIP_STRIDE - 1
            while (low < high) {
                val middle = (low + high) / 2
                if (isPast(stride[middle])) high = middle else low = middle + 1
            }
            val result = stride[low]
            return if (abs(result) > MAX_DIP || timeAt(GEOMETRIC_ZENITH + result) == null) Double.NaN else result
        }
    }

    /**
     * The instant at which the [local mean time](https://en.wikipedia.org/wiki/Local_mean_time) of the location, that of
     * its longitude, is [localTime] on [localDate].
     */
    fun getLocalMeanTime(localTime: LocalTime): Instant {
        val offset = truncate(geoLocation.longitude * 4 * NANOS_PER_MINUTE).toLong().nanoseconds
        return LocalDateTime(adjustedLocalDate, localTime).toInstant(TimeZone.UTC) - offset
    }

    private class AdjustedDate(val date: LocalDate, val longitude: Double, val timeZone: TimeZone, val adjusted: LocalDate)

    // Every time of the day needs it, and looking up a time zone costs more than the rest of the calculation.
    private var lastAdjustedDate: AdjustedDate? = null

    /** [localDate], moved by a day in the time zones on the other side of the [antimeridian][GeoLocation.getAntimeridianAdjustment]. */
    protected val adjustedLocalDate: LocalDate
        get() {
            val date = localDate
            val location = geoLocation
            lastAdjustedDate?.let {
                if ((it.date === date || it.date == date) && it.longitude == location.longitude &&
                    (it.timeZone === location.timeZone || it.timeZone == location.timeZone)
                ) return it.adjusted
            }
            return adjust(date).also { lastAdjustedDate = AdjustedDate(date, location.longitude, location.timeZone, it) }
        }

    private fun adjust(date: LocalDate): LocalDate {
        val days = geoLocation.getAntimeridianAdjustment(LocalDateTime(date, MIDNIGHT).toInstant(geoLocation.timeZone))
        return if (days == 0) date else date.plus(days, DateTimeUnit.DAY)
    }

    /** 0:00 at the beginning of [localDate]. */
    protected val midnightLastNight: Instant
        get() = LocalDateTime(localDate, MIDNIGHT).toInstant(geoLocation.timeZone)

    /** 0:00 at the end of [localDate]. */
    protected val midnightTonight: Instant
        get() = LocalDateTime(localDate.plus(1, DateTimeUnit.DAY), MIDNIGHT).toInstant(geoLocation.timeZone)

    /** A calendar of the same class with the same settings, that shares none of them. */
    open fun copy(): AstronomicalCalendar = copySettingsTo(AstronomicalCalendar(geoLocation.copy(), localDate))

    /** Copies the settings of this class that the constructor does not take to [other], for the implementations of [copy]. */
    internal fun <T : AstronomicalCalendar> copySettingsTo(other: T): T {
        other.astronomicalCalculator = astronomicalCalculator.copy()
        return other
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AstronomicalCalendar || this::class != other::class) return false
        return localDate == other.localDate && geoLocation == other.geoLocation &&
            astronomicalCalculator == other.astronomicalCalculator
    }

    override fun hashCode(): Int {
        var result = localDate.hashCode()
        result = 31 * result + geoLocation.hashCode()
        return 31 * result + astronomicalCalculator.hashCode()
    }

    companion object {
        /** The zenith of the geometric horizon, 90°. The calculators take it to mean sunrise and sunset, and adjust it. */
        const val GEOMETRIC_ZENITH: Double = 90.0

        /** The sun's zenith at civil twilight, 96°. */
        const val CIVIL_ZENITH: Double = 96.0

        /** The sun's zenith at nautical twilight, 102°. */
        const val NAUTICAL_ZENITH: Double = 102.0

        /** The sun's zenith at astronomical twilight, 108°. */
        const val ASTRONOMICAL_ZENITH: Double = 108.0

        const val MINUTE_MILLIS: Long = 60_000L
        const val HOUR_MILLIS: Long = 3_600_000L

        internal const val NANOS_PER_MINUTE = 6e10
        private const val NANOS_PER_HOUR = 3.6e12

        private const val DIP_STEP = 0.0001
        private const val MAX_DIP = 30.0
        private const val DIP_STRIDE = 512

        internal val MIDNIGHT = LocalTime(0, 0)

        /** [time] moved by [offset], or `null` if one of them is. */
        fun getTimeOffset(time: Instant?, offset: Duration?): Instant? =
            if (time == null || offset == null) null else time + offset

        /** [time] moved by [offset] milliseconds, or `null` if it is or if the offset is [Long.MIN_VALUE]. */
        @Deprecated("Use a Duration", ReplaceWith("getTimeOffset(time, offset.milliseconds)", "kotlin.time.Duration.Companion.milliseconds"))
        fun getTimeOffset(time: Instant?, offset: Long): Instant? =
            if (time == null || offset == Long.MIN_VALUE) null else time + offset.milliseconds
    }
}
