/*
 * Zmanim Java API
 * Copyright (C) 2004-2026 Eliyahu Hershfeld
 *
 * This library is free software; you can redistribute it and/or modify it under the terms of the GNU Lesser General
 * Public License as published by the Free Software Foundation; either version 2.1 of the License, or (at your option)
 * any later version.
 *
 * This library is distributed in the hope that it will be useful,but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the GNU Lesser General Public License for more
 * details.
 * You should have received a copy of the GNU Lesser General Public License along with this library; if not, write to
 * the Free Software Foundation, Inc., 51 Franklin Street, Fifth Floor, Boston, MA  02110-1301  USA,
 * or connect to: https://www.gnu.org/licenses/old-licenses/lgpl-2.1.html
 */
package io.github.kdroidfilter.kosherkotlin.util

import kotlinx.datetime.TimeZone
import kotlinx.datetime.offsetIn
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan
import kotlin.time.Instant

/**
 * A location, with the latitude, the longitude, the elevation and the time zone that the calculations need.
 *
 * @property timeZone the time zone of the location
 * @property locationName the name of the location, for display, such as `Lakewood, NJ`
 * @author © Eliyahu Hershfeld 2004 - 2026
 */
class GeoLocation(var timeZone: TimeZone, var locationName: String) {

    /**
     * The degrees of latitude, from -90 to 90, negative south of the equator. It is 40.0721 for Lakewood, NJ.
     *
     * @throws IllegalArgumentException if set to a value out of the range.
     */
    var latitude: Double = 0.0
        set(value) {
            require(value in -90.0..90.0) { "Latitude must be between -90 and 90" }
            field = value
        }

    /**
     * The degrees of longitude, from -180 to 180, negative west of the
     * [Prime Meridian](https://en.wikipedia.org/wiki/Prime_Meridian) (Greenwich). It is -74.2400 for Lakewood, NJ.
     *
     * @throws IllegalArgumentException if set to a value out of the range.
     */
    var longitude: Double = 0.0
        set(value) {
            require(value in -180.0..180.0) { "Longitude must be between -180 and 180" }
            field = value
        }

    /**
     * The elevation above sea level, in meters.
     *
     * @throws IllegalArgumentException if set to a negative or infinite value: a place below sea level sees no further
     * than one at sea level.
     */
    var elevation: Double = 0.0
        set(value) {
            validateElevation(value, "Elevation")
            field = value
        }

    /**
     * The elevation, in meters, of the horizon to the east, where the sun rises. It is taken off the [elevation] for the
     * adjustment of sunrise. 0, the default, is an horizon at sea level.
     *
     * @see sunriseElevation
     * @throws IllegalArgumentException if set to a negative or infinite value.
     */
    var horizonElevationAtSunrise: Double = 0.0
        set(value) {
            validateElevation(value, "Horizon elevation")
            field = value
        }

    /** The elevation, in meters, of the horizon to the west, where the sun sets. See [horizonElevationAtSunrise]. */
    var horizonElevationAtSunset: Double = 0.0
        set(value) {
            validateElevation(value, "Horizon elevation")
            field = value
        }

    private fun validateElevation(value: Double, name: String) {
        require(!(value < 0)) { "$name cannot be negative" }
        require(value.isFinite()) { "$name cannot be NaN or infinite" }
    }

    /** The elevation above the horizon to the east, the one that makes sunrise earlier. Never negative. */
    val sunriseElevation: Double get() = max(elevation - horizonElevationAtSunrise, 0.0)

    /** The elevation above the horizon to the west, the one that makes sunset later. Never negative. */
    val sunsetElevation: Double get() = max(elevation - horizonElevationAtSunset, 0.0)

    /** A location at sea level. */
    constructor(name: String, latitude: Double, longitude: Double, timeZone: TimeZone) :
        this(name, latitude, longitude, 0.0, timeZone)

    /** A location at an [elevation] in meters. */
    constructor(name: String, latitude: Double, longitude: Double, elevation: Double, timeZone: TimeZone) : this(timeZone, name) {
        this.latitude = latitude
        this.longitude = longitude
        this.elevation = elevation
    }

    /** A location at an [elevation] in meters, with the elevations of its horizons. */
    constructor(
        name: String,
        latitude: Double,
        longitude: Double,
        elevation: Double,
        horizonElevationAtSunrise: Double,
        horizonElevationAtSunset: Double,
        timeZone: TimeZone,
    ) : this(name, latitude, longitude, elevation, timeZone) {
        this.horizonElevationAtSunrise = horizonElevationAtSunrise
        this.horizonElevationAtSunset = horizonElevationAtSunset
    }

    /** The [Royal Observatory, Greenwich](https://www.rmg.co.uk/royal-observatory), in UTC. */
    constructor() : this("Greenwich, England", 51.4772, 0.0, TimeZone.UTC)

    /**
     * The coordinates given by a device. An elevation below sea level is taken as sea level, and a missing time zone as
     * the one of the system.
     */
    constructor(location: Location) : this(
        location.locationName ?: "",
        location.latitude,
        location.longitude,
        location.elevation?.coerceAtLeast(0.0) ?: 0.0,
        location.tz ?: TimeZone.currentSystemDefault(),
    )

    /**
     * Sets the latitude in degrees, [minutes and seconds of arc](https://en.wikipedia.org/wiki/Minute_of_arc).
     *
     * @param direction `N` or `S`
     */
    fun setLatitude(degrees: Int, minutes: Int, seconds: Double, direction: String): GeoLocation {
        require(direction == "N" || direction == "S") { "Latitude direction must be N or S" }
        val value = toDecimalDegrees(degrees, minutes, seconds)
        latitude = if (direction == "S") -value else value
        return this
    }

    /**
     * Sets the longitude in degrees, [minutes and seconds of arc](https://en.wikipedia.org/wiki/Minute_of_arc).
     *
     * @param direction `E` or `W`
     */
    fun setLongitude(degrees: Int, minutes: Int, seconds: Double, direction: String): GeoLocation {
        require(direction == "E" || direction == "W") { "Longitude direction must be E or W" }
        val value = toDecimalDegrees(degrees, minutes, seconds)
        longitude = if (direction == "W") -value else value
        return this
    }

    private fun toDecimalDegrees(degrees: Int, minutes: Int, seconds: Double): Double {
        require(degrees >= 0 && minutes >= 0 && seconds >= 0) { "Use a direction of S or W instead of negative values" }
        return degrees + (minutes + seconds / 60.0) / 60.0
    }

    /**
     * The offset, in milliseconds, of the [local mean time](https://en.wikipedia.org/wiki/Local_mean_time) from the clock
     * at [instant]. It is positive east of the meridian of the time zone. Lakewood, NJ is 3 minutes and 10 seconds ahead
     * of its standard time, and 56 minutes and 50 seconds behind its daylight saving time.
     */
    fun getLocalMeanTimeOffset(instant: Instant): Long =
        (longitude * 4 * MINUTE_MILLIS - instant.offsetIn(timeZone).totalSeconds * 1000.0).toLong()

    /**
     * The days to add to the date at [instant] for a time zone on the other side of the
     * [antimeridian](https://en.wikipedia.org/wiki/180th_meridian): -1, 0 or 1, and 0 nearly everywhere.
     *
     * The calculations take the date to change at the antimeridian. Apia, Samoa, at a longitude of -171.75, is in UTC+13:
     * its sunrise of February 3 is the one that the coordinates alone would date February 2.
     */
    fun getAntimeridianAdjustment(instant: Instant): Int {
        val localHoursOffset = getLocalMeanTimeOffset(instant) / HOUR_MILLIS
        return when {
            localHoursOffset >= 20 -> 1
            localHoursOffset <= -20 -> -1
            else -> 0
        }
    }

    /**
     * Calculate the initial [geodesic](https://en.wikipedia.org/wiki/Great_circle) bearing between this
     * Object and a second Object passed to this method using [Thaddeus Vincenty's](https://en.wikipedia.org/wiki/Thaddeus_Vincenty) inverse formula See T Vincenty, "[Direct and Inverse Solutions of Geodesics on the Ellipsoid
     * with application of nested equations](https://www.ngs.noaa.gov/PUBS_LIB/inverse.pdf)", Survey Review, vol XXII no 176, 1975
     *
     * @param location
     * the destination location
     * @return the initial bearing
     */
    fun getGeodesicInitialBearing(location: GeoLocation): Double = vincentyFormula(location, INITIAL_BEARING)

    /**
     * Calculate the final [geodesic](https://en.wikipedia.org/wiki/Great_circle) bearing between this Object
     * and a second Object passed to this method using [Thaddeus
     * Vincenty's](https://en.wikipedia.org/wiki/Thaddeus_Vincenty) inverse formula See T Vincenty, "[Direct and
     * Inverse Solutions of Geodesics on the Ellipsoid with application of nested equations](https://www.ngs.noaa.gov/PUBS_LIB/inverse.pdf)", Survey Review, vol
     * XXII no 176, 1975
     *
     * @param location
     * the destination location
     * @return the final bearing
     */
    fun getGeodesicFinalBearing(location: GeoLocation): Double = vincentyFormula(location, FINAL_BEARING)

    /**
     * Calculate [geodesic distance](https://en.wikipedia.org/wiki/Great-circle_distance) in Meters between
     * this Object and a second Object passed to this method using [Thaddeus Vincenty's](https://en.wikipedia.org/wiki/Thaddeus_Vincenty) inverse formula See T Vincenty, "[Direct and Inverse Solutions of Geodesics on the Ellipsoid
     * with application of nested equations](https://www.ngs.noaa.gov/PUBS_LIB/inverse.pdf)", Survey Review, vol XXII no 176, 1975
     *
     * @param location
     * the destination location
     * @return the geodesic distance in Meters
     */
    fun getGeodesicDistance(location: GeoLocation): Double = vincentyFormula(location, DISTANCE)

    /**
     * Calculate [geodesic distance](https://en.wikipedia.org/wiki/Great-circle_distance) in Meters between
     * this Object and a second Object passed to this method using [Thaddeus Vincenty's](https://en.wikipedia.org/wiki/Thaddeus_Vincenty) inverse formula See T Vincenty, "[Direct and Inverse Solutions of Geodesics on the Ellipsoid
     * with application of nested equations](https://www.ngs.noaa.gov/PUBS_LIB/inverse.pdf)", Survey Review, vol XXII no 176, 1975
     *
     * @param location
     * the destination location
     * @param formula
     * This formula calculates initial bearing ([.INITIAL_BEARING]), final bearing (
     * [.FINAL_BEARING]) and distance ([.DISTANCE]).
     * @return geodesic distance in Meters
     */
    private fun vincentyFormula(location: GeoLocation, formula: Int): Double {
        val a = 6378137.0
        val b = 6356752.3142
        val f = 1 / 298.257223563 // WGS-84 ellipsiod
        val L = toRadians(location.longitude - longitude)
        val U1 = atan((1 - f) * tan(toRadians(latitude)))
        val U2 = atan((1 - f) * tan(toRadians(location.latitude)))
        val sinU1 = sin(U1)
        val cosU1 = cos(U1)
        val sinU2 = sin(U2)
        val cosU2 = cos(U2)
        var lambda = L
        var lambdaP = 2 * PI
        var iterLimit = 20.0
        var sinLambda = 0.0
        var cosLambda = 0.0
        var sinSigma = 0.0
        var cosSigma = 0.0
        var sigma = 0.0
        var sinAlpha: Double
        var cosSqAlpha = 0.0
        var cos2SigmaM = 0.0
        var C: Double
        while (abs(lambda - lambdaP) > 1e-12 && --iterLimit > 0) {
            sinLambda = sin(lambda)
            cosLambda = cos(lambda)
            sinSigma = sqrt(
                cosU2 * sinLambda * (cosU2 * sinLambda)
                        + (cosU1 * sinU2 - sinU1 * cosU2 * cosLambda) * (cosU1 * sinU2 - sinU1 * cosU2 * cosLambda)
            )
            if (sinSigma == 0.0) return 0.0 // co-incident points
            cosSigma = sinU1 * sinU2 + cosU1 * cosU2 * cosLambda
            sigma = atan2(sinSigma, cosSigma)
            sinAlpha = cosU1 * cosU2 * sinLambda / sinSigma
            cosSqAlpha = 1 - sinAlpha * sinAlpha
            cos2SigmaM = cosSigma - 2 * sinU1 * sinU2 / cosSqAlpha
            if (cos2SigmaM.isNaN()) cos2SigmaM = 0.0 // equatorial line: cosSqAlpha=0 (§6)
            C = f / 16 * cosSqAlpha * (4 + f * (4 - 3 * cosSqAlpha))
            lambdaP = lambda
            lambda = L + ((1 - C) * f * sinAlpha
                    * (sigma + C * sinSigma * (cos2SigmaM + C * cosSigma * (-1 + 2 * cos2SigmaM * cos2SigmaM))))
        }
        if (iterLimit == 0.0) return Double.NaN // formula failed to converge
        val uSq = cosSqAlpha * (a * a - b * b) / (b * b)
        val A = 1 + uSq / 16384 * (4096 + uSq * (-768 + uSq * (320 - 175 * uSq)))
        val B = uSq / 1024 * (256 + uSq * (-128 + uSq * (74 - 47 * uSq)))
        val deltaSigma = (B
                * sinSigma
                * (cos2SigmaM + B
                / 4
                * (cosSigma * (-1 + 2 * cos2SigmaM * cos2SigmaM) - (B / 6 * cos2SigmaM
                * (-3 + 4 * sinSigma * sinSigma) * (-3 + 4 * cos2SigmaM * cos2SigmaM)))))
        val distance = b * A * (sigma - deltaSigma)

        // initial bearing
        val fwdAz = toDegrees(atan2(cosU2 * sinLambda, cosU1 * sinU2 - sinU1 * cosU2 * cosLambda))

        // final bearing
        val revAz = toDegrees(atan2(cosU1 * sinLambda, -sinU1 * cosU2 + cosU1 * sinU2 * cosLambda))
        return when (formula) {
            DISTANCE -> distance
            INITIAL_BEARING -> fwdAz
            FINAL_BEARING -> revAz
            else -> Double.NaN // should never happen
        }
    }

    /**
     * Returns the [rhumb line](https://en.wikipedia.org/wiki/Rhumb_line) bearing from the current location to
     * the GeoLocation passed in.
     *
     * @param location
     * destination location
     * @return the bearing in degrees
     */
    fun getRhumbLineBearing(location: GeoLocation): Double {
        var dLon = toRadians(location.longitude - longitude)
        val dPhi = ln(
            tan(toRadians(location.latitude) / 2 + PI / 4)
                    / tan(toRadians(latitude) / 2 + PI / 4)
        )
        if (abs(dLon) > PI) dLon = if (dLon > 0) -(2 * PI - dLon) else 2 * PI + dLon
        return toDegrees(atan2(dLon, dPhi))
    }

    /**
     * Returns the [rhumb line](https://en.wikipedia.org/wiki/Rhumb_line) distance from the current location
     * to the GeoLocation passed in.
     *
     * @param location
     * the destination location
     * @return the distance in Meters
     */
    fun getRhumbLineDistance(location: GeoLocation): Double {
        val earthRadius = 6378137.0 // Earth's radius in meters (WGS-84)
        val dLat = toRadians(location.latitude) - toRadians(latitude)
        var dLon = abs(toRadians(location.longitude) - toRadians(longitude))
        val dPhi = ln(
            tan(toRadians(location.latitude) / 2 + PI / 4)
                    / tan(toRadians(latitude) / 2 + PI / 4)
        )
        var q = dLat / dPhi
        if (!(abs(q) <= Double.MAX_VALUE)) {
            q = cos(toRadians(latitude))
        }
        // if dLon over 180° take shorter rhumb across 180° meridian:
        if (dLon > PI) {
            dLon = 2 * PI - dLon
        }
        val d = sqrt(dLat * dLat + q * q * dLon * dLon)
        return d * earthRadius
    }

    /** The location in XML, in the format of KosherJava, but for the display name of the time zone, which is its id. */
    fun toXML(): String = "<GeoLocation>\n" +
        "\t<LocationName>${escapeXml(locationName)}</LocationName>\n" +
        "\t<Latitude>${latitude.format()}</Latitude>\n" +
        "\t<Longitude>${longitude.format()}</Longitude>\n" +
        "\t<Elevation>${elevation.format()} Meters</Elevation>\n" +
        "\t<HorizonElevationAtSunrise>${horizonElevationAtSunrise.format()} Meters</HorizonElevationAtSunrise>\n" +
        "\t<HorizonElevationAtSunset>${horizonElevationAtSunset.format()} Meters</HorizonElevationAtSunset>\n" +
        "\t<TimezoneName>${escapeXml(timeZone.id)}</TimezoneName>\n" +
        "\t<TimeZoneDisplayName>${escapeXml(timeZone.id)}</TimeZoneDisplayName>\n" +
        "</GeoLocation>"

    /** A copy, with the given properties changed. */
    fun copy(
        timeZone: TimeZone = this.timeZone,
        locationName: String = this.locationName,
        latitude: Double = this.latitude,
        longitude: Double = this.longitude,
        elevation: Double = this.elevation,
        horizonElevationAtSunrise: Double = this.horizonElevationAtSunrise,
        horizonElevationAtSunset: Double = this.horizonElevationAtSunset,
    ): GeoLocation = GeoLocation(
        locationName, latitude, longitude, elevation, horizonElevationAtSunrise, horizonElevationAtSunset, timeZone
    )

    override fun equals(other: Any?): Boolean = this === other || other is GeoLocation &&
        latitude == other.latitude &&
        longitude == other.longitude &&
        elevation == other.elevation &&
        horizonElevationAtSunrise == other.horizonElevationAtSunrise &&
        horizonElevationAtSunset == other.horizonElevationAtSunset &&
        locationName == other.locationName &&
        timeZone == other.timeZone

    override fun hashCode(): Int {
        // -0.0 equals 0.0, and has to hash like it
        var result = (latitude + 0.0).hashCode()
        result = 31 * result + (longitude + 0.0).hashCode()
        result = 31 * result + (elevation + 0.0).hashCode()
        result = 31 * result + (horizonElevationAtSunrise + 0.0).hashCode()
        result = 31 * result + (horizonElevationAtSunset + 0.0).hashCode()
        result = 31 * result + locationName.hashCode()
        return 31 * result + timeZone.hashCode()
    }

    override fun toString(): String =
        "\nLocation Name:\t\t\t$locationName" +
            "\nLatitude:\t\t\t${latitude.format()}\u00B0" +
            "\nLongitude:\t\t\t${longitude.format()}\u00B0" +
            "\nElevation:\t\t\t${elevation.format()} Meters" +
            "\nHorizon Elevation At Sunrise:\t${horizonElevationAtSunrise.format()} Meters" +
            "\nHorizon Elevation At Sunset:\t${horizonElevationAtSunset.format()} Meters" +
            "\nTimezone ID:\t\t\t${timeZone.id}" +
            "\nTimezone Display Name:\t\t${timeZone.id}"

    /** The same on every target: JavaScript has no `.0`. */
    private fun Double.format(): String = toString().let { if (it.all { c -> c == '-' || c in '0'..'9' }) "$it.0" else it }

    private fun escapeXml(text: String): String = buildString(text.length) {
        for (c in text) when (c) {
            '&' -> append("&amp;")
            '<' -> append("&lt;")
            '>' -> append("&gt;")
            '"' -> append("&quot;")
            '\'' -> append("&apos;")
            else -> append(c)
        }
    }

    private companion object {
        const val DISTANCE = 0
        const val INITIAL_BEARING = 1
        const val FINAL_BEARING = 2
        const val MINUTE_MILLIS = 60_000.0
        const val HOUR_MILLIS = 3_600_000.0
    }
}
