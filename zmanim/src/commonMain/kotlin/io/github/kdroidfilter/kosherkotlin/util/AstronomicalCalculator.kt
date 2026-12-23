package io.github.kdroidfilter.kosherkotlin.util

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number
import kotlin.math.acos
import kotlin.time.Instant

/**
 * An abstract class that all sun time calculating classes extend. This allows the algorithm used to be changed at
 * runtime, easily allowing comparison the results of using different algorithms.
 *
 * Every time is in UTC, as a fraction of hours in `[0, 24)`: 5:45 is `5.75`. A sun that never reaches the requested
 * zenith gives `NaN`.
 *
 * @author © Eliyahu Hershfeld 2004 - 2026, for KosherJava
 */
abstract class AstronomicalCalculator {

    /**
     * The refraction, in degrees, added to the zenith of sunrise and sunset. The default is 34 arc minutes. *Calendrical
     * Calculations* lists the average as 34.478885263888294 arc minutes.
     */
    var refraction: Double = 34 / 60.0
        set(value) {
            field = value
            clearResultCache()
        }

    /**
     * The radius of the sun, in degrees, added to the zenith of sunrise and sunset. The default is 16 arc minutes, but it
     * is only used once it is set, or once [isUseApparentSolarRadius] is turned off: setting it turns that off.
     */
    var solarRadius: Double = 16 / 60.0
        set(value) {
            require(value >= 0) { "Solar radius must be a non-negative number" }
            field = value
            isUseApparentSolarRadius = false
        }

    /**
     * Whether sunrise and sunset use the [apparent radius of the sun][getApparentSolarRadius] on their day, between
     * 0.2622° in July and 0.2711° in January, rather than the fixed [solarRadius]. On by default.
     */
    var isUseApparentSolarRadius: Boolean = true
        set(value) {
            field = value
            clearResultCache()
        }

    /** The radius of the earth in KM, for the elevation adjustment. The default is the mean radius of the IUGG. */
    var earthRadius: Double = 6371.0088
        set(value) {
            field = value
            clearResultCache()
        }

    /**
     * Whether the times of a day are kept, so that a sunrise shared by a dozen *zmanim* is calculated once. On by default.
     * The results are the same either way.
     */
    var isUseResultCache: Boolean = true
        set(value) {
            field = value
            clearResultCache()
        }

    /** The descriptive name of the algorithm. */
    abstract val calculatorName: String

    /**
     * The UTC time at which the center of the sun rises through [zenith] on [date].
     *
     * @param zenith the angle below the vertical. Exactly 90° is sunrise, to which the radius of the sun, the refraction
     * and the elevation are added. Any other zenith is taken as it is.
     * @param adjustForElevation whether to account for the [elevation][GeoLocation.sunriseElevation] of the location.
     */
    abstract fun getUTCSunrise(date: LocalDate, geoLocation: GeoLocation, zenith: Double, adjustForElevation: Boolean): Double

    /** The UTC time at which the center of the sun sets through [zenith] on [date]. See [getUTCSunrise]. */
    abstract fun getUTCSunset(date: LocalDate, geoLocation: GeoLocation, zenith: Double, adjustForElevation: Boolean): Double

    /** The UTC time of solar noon, the upper transit of the sun, on [date]. */
    abstract fun getUTCNoon(date: LocalDate, geoLocation: GeoLocation): Double

    /** The UTC time of solar midnight, the lower transit of the sun, at the end of [date]. */
    abstract fun getUTCMidnight(date: LocalDate, geoLocation: GeoLocation): Double

    /**
     * The UTC time at which the sun is at [azimuth] on [date], `NaN` if it never is.
     *
     * @param azimuth 90° (due east) or 270° (due west).
     * @throws IllegalArgumentException for any other azimuth.
     */
    abstract fun getTimeAtAzimuth(date: LocalDate, geoLocation: GeoLocation, azimuth: Double): Double

    /** The elevation of the sun above the horizon at [instant], in degrees, corrected for refraction. */
    abstract fun getSolarElevation(instant: Instant, geoLocation: GeoLocation): Double

    /** The azimuth of the sun at [instant], in degrees from the north, eastward. */
    abstract fun getSolarAzimuth(instant: Instant, geoLocation: GeoLocation): Double

    /** A calculator of the same class with the same settings. */
    abstract fun copy(): AstronomicalCalculator

    /** Copies the settings of this class to [other], for the implementations of [copy]. */
    protected fun <T : AstronomicalCalculator> copySettingsTo(other: T): T {
        other.refraction = refraction
        other.solarRadius = solarRadius
        other.isUseApparentSolarRadius = isUseApparentSolarRadius
        other.earthRadius = earthRadius
        other.isUseResultCache = isUseResultCache
        return other
    }

    /** The degrees by which the horizon drops for an observer at [elevation] meters. */
    fun getElevationAdjustment(elevation: Double): Double =
        toDegrees(acos(earthRadius / (earthRadius + (elevation / 1000))))

    /**
     * The [zenith] to calculate for: exactly 90° is sunrise or sunset, to which the radius of the sun on [date], the
     * [refraction] and the [elevation adjustment][getElevationAdjustment] are added. Any other zenith is unchanged.
     */
    protected fun adjustZenith(zenith: Double, elevation: Double, date: LocalDate): Double =
        if (zenith == GEOMETRIC_ZENITH) horizonZenith(date, elevation) else zenith

    /**
     * The zenith of the apparent horizon on [date], seen from [elevation] meters: where the center of the sun is when its
     * upper limb touches the horizon.
     */
    fun horizonZenith(date: LocalDate, elevation: Double = 0.0): Double {
        val radius = if (isUseApparentSolarRadius) getApparentSolarRadius(date) else solarRadius
        return GEOMETRIC_ZENITH + (radius + refraction + getElevationAdjustment(elevation))
    }

    /**
     * The apparent radius of the sun on [date], in degrees. It depends on the distance of the earth, and hardly varies
     * from one year to the next: the values are those of 2050.
     */
    fun getApparentSolarRadius(date: LocalDate): Double {
        val month = date.month.number
        val day = if (month == 2 && date.day == 29) 28 else date.day
        return SOLAR_RADIUS_BY_DAY_OF_YEAR[DAYS_BEFORE_MONTH[month - 1] + day - 1]
    }

    /**
     * Whether the results depend on nothing but the arguments and the settings that call [clearResultCache], and may be
     * cached. A calculator of your own has to say so.
     */
    protected open val isResultCacheable: Boolean get() = false

    // Each cache is replaced as a whole, and each of its slots holds an immutable result: a race between two threads
    // costs a calculation, never a wrong time, and there is no lock to take.
    private var resultCaches: Array<ResultCache> = emptyArray()

    /** Forgets the cached results. To be called by a subclass when a setting of its own changes. */
    protected fun clearResultCache() {
        resultCaches = emptyArray()
    }

    /** [getUTCSunrise], through the cache. */
    fun getCachedUTCSunrise(date: LocalDate, geoLocation: GeoLocation, zenith: Double, adjustForElevation: Boolean): Double =
        cached(date, geoLocation, zenith, if (adjustForElevation) 0 else 1) {
            getUTCSunrise(date, geoLocation, zenith, adjustForElevation)
        }

    /** [getUTCSunset], through the cache. */
    fun getCachedUTCSunset(date: LocalDate, geoLocation: GeoLocation, zenith: Double, adjustForElevation: Boolean): Double =
        cached(date, geoLocation, zenith, if (adjustForElevation) 2 else 3) {
            getUTCSunset(date, geoLocation, zenith, adjustForElevation)
        }

    /** [getUTCNoon], through the cache. */
    fun getCachedUTCNoon(date: LocalDate, geoLocation: GeoLocation): Double =
        cached(date, geoLocation, 0.0, 4) { getUTCNoon(date, geoLocation) }

    /** [getUTCMidnight], through the cache. */
    fun getCachedUTCMidnight(date: LocalDate, geoLocation: GeoLocation): Double =
        cached(date, geoLocation, 0.0, 5) { getUTCMidnight(date, geoLocation) }

    private inline fun cached(date: LocalDate, geoLocation: GeoLocation, zenith: Double, event: Int, calculate: () -> Double): Double {
        if (!isUseResultCache || !isResultCacheable) return calculate()
        val results = resultCacheOf(date, geoLocation).results
        val slot = ((zenith * 100).toInt() * 6 + event) and (RESULT_CACHE_SLOTS - 1)
        val result = results[slot]
        if (result != null && result.zenith == zenith && result.event == event) return result.time
        val time = calculate()
        results[slot] = CachedResult(zenith, event, time)
        return time
    }

    private fun resultCacheOf(date: LocalDate, geoLocation: GeoLocation): ResultCache {
        val caches = resultCaches
        for (cache in caches) if (cache.matches(date, geoLocation)) return cache
        val cache = ResultCache(date, geoLocation)
        resultCaches = Array(minOf(caches.size + 1, RESULT_CACHE_DAYS)) { if (it == 0) cache else caches[it - 1] }
        return cache
    }

    private class CachedResult(val zenith: Double, val event: Int, val time: Double)

    /** The results of one day at one location, whose values are copied because a [GeoLocation] is mutable. */
    private class ResultCache(private val date: LocalDate, geoLocation: GeoLocation) {
        private val latitude = geoLocation.latitude
        private val longitude = geoLocation.longitude
        private val elevation = geoLocation.elevation
        private val horizonAtSunrise = geoLocation.horizonElevationAtSunrise
        private val horizonAtSunset = geoLocation.horizonElevationAtSunset
        val results = arrayOfNulls<CachedResult>(RESULT_CACHE_SLOTS)

        fun matches(date: LocalDate, geoLocation: GeoLocation): Boolean =
            latitude == geoLocation.latitude && longitude == geoLocation.longitude &&
                (this.date === date || this.date == date) &&
                elevation == geoLocation.elevation &&
                horizonAtSunrise == geoLocation.horizonElevationAtSunrise &&
                horizonAtSunset == geoLocation.horizonElevationAtSunset
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is AstronomicalCalculator || this::class != other::class) return false
        return earthRadius == other.earthRadius && refraction == other.refraction && solarRadius == other.solarRadius &&
            isUseApparentSolarRadius == other.isUseApparentSolarRadius
    }

    override fun hashCode(): Int {
        var result = earthRadius.hashCode()
        result = 31 * result + refraction.hashCode()
        result = 31 * result + solarRadius.hashCode()
        return 31 * result + isUseApparentSolarRadius.hashCode()
    }

    companion object {
        /** The days kept by the cache: a day, the next one for *chatzos halayla*, and one to go back to. */
        private const val RESULT_CACHE_DAYS = 3

        /** A power of two, several times the sixty or so times that all the *zmanim* of a day need. */
        private const val RESULT_CACHE_SLOTS = 256

        private val DAYS_BEFORE_MONTH = intArrayOf(0, 31, 59, 90, 120, 151, 181, 212, 243, 273, 304, 334)

        /** A new calculator of the default class, the [NOAACalculator]. */
        val default: AstronomicalCalculator
            get() = NOAACalculator()
    }
}
