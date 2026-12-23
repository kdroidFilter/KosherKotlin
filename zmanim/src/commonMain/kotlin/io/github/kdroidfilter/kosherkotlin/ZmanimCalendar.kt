/*
 * Zmanim Java API
 * Copyright (C) 2004-2022 Eliyahu Hershfeld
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

import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishCalendar
import io.github.kdroidfilter.kosherkotlin.metadata.ZmanAuthority
import io.github.kdroidfilter.kosherkotlin.metadata.ZmanCalculationMethod
import io.github.kdroidfilter.kosherkotlin.metadata.ZmanDefinition
import io.github.kdroidfilter.kosherkotlin.metadata.ZmanType
import io.github.kdroidfilter.kosherkotlin.util.GeoLocation
import kotlin.time.Instant
import io.github.kdroidfilter.kosherkotlin.metadata.UsesElevation
import io.github.kdroidfilter.kosherkotlin.metadata.ZmanCalculationMethod.Companion.degrees
import kotlin.math.truncate
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import kotlinx.datetime.todayIn
import kotlin.time.Clock

/**
 * The ZmanimCalendar is a specialized calendar that can calculate sunrise, sunset and Jewish *zmanim*
 * (religious times) for prayers and other Jewish religious duties. This class contains the main functionality of the
 * *Zmanim* library. For a much more extensive list of *zmanim*, use the [ComprehensiveZmanimCalendar] that
 * extends this class. See documentation for the [ComprehensiveZmanimCalendar] and [AstronomicalCalendar] for
 * simple examples on using the API.
 * **Elevation based *zmanim* (even sunrise and sunset) should not be used *lekula* without the guidance
 * of a *posek***. According to Rabbi Dovid Yehudah Bursztyn in his
 * [Zmanim Kehilchasam, 7th edition](https://www.worldcat.org/oclc/1158574217) chapter 2, section 7 (pages 181-182)
 * and section 9 (pages 186-187), no *zmanim* besides sunrise and sunset should use elevation. However, Rabbi Yechiel
 * Avrahom Zilber in the [Birur Halacha Vol. 6](https://hebrewbooks.org/51654) Ch. 58 Pages
 * [&amp;34](https://hebrewbooks.org/pdfpager.aspx?req=51654&amp;pgnum=42) and
 * [&amp;42](https://hebrewbooks.org/pdfpager.aspx?req=51654&amp;pgnum=50) is of the opinion that elevation should be
 * accounted for in *zmanim* calculations. Related to this, Rabbi Yaakov Karp in [Shimush Zekeinim](https://www.worldcat.org/oclc/919472094), Ch. 1, page 17 states that obstructing horizons should
 * be factored into *zmanim* calculations. The setting defaults to false (elevation will not be used for
 * *zmanim* calculations besides sunrise and sunset), unless the setting is changed to true in [isUseElevation]. This will impact sunrise and sunset-based *zmanim* such as [sunrise],
 * [sunset], [sofZmanShmaGRA], *alos*-based *zmanim* such as [sofZmanShmaMGA72Minutes]
 * that are based on a fixed offset of sunrise or sunset and *zmanim* based on a percentage of the day such as
 * [ComprehensiveZmanimCalendar.sofZmanShmaMGA90MinutesZmanis] that are based on sunrise and sunset. Even when set to
 * true it will not impact *zmanim* that are a degree-based offset of sunrise and sunset, such as [ComprehensiveZmanimCalendar.sofZmanShmaMGA16Point1Degrees] or [ComprehensiveZmanimCalendar.sofZmanShmaBaalHatanya] since
 * these *zmanim* are not linked to sunrise or sunset times (the calculations are based on the astronomical definition of
 * sunrise and sunset calculated in a vacuum with the solar radius above the horizon), and are therefore not impacted by the use
 * of elevation.
 * For additional information on the *halachic* impact of elevation on *zmanim* see:
 *
 *  * [Zmanei Halacha Lema'aseh](https://www.nli.org.il/en/books/NNL_ALEPH002542826/NLI) 4th edition by [Rabbi Yedidya Manat](http://beinenu.com/rabbis/%D7%94%D7%A8%D7%91-%D7%99%D7%93%D7%99%D7%93%D7%99%D7%94-%D7%9E%D7%A0%D7%AA).
 * See section 1, pages 11-12 for a very concise write-up, with details in section 2, pages 37 - 63 and 133 - 151.
 *  * [Zmanim Kehilchasam](https://www.worldcat.org/oclc/1158574217) 7th edition, by Rabbi Dovid Yehuda Burstein,  vol 1,
 * chapter 2, pages 95 - 188.
 *  * [Hazmanim Bahalacha](https://www.worldcat.org/oclc/36089452) by Rabbi Chaim Banish , perek 7, pages 53 - 63.
 *
 *
 *
 * **Note:** It is important to read the technical notes on top of the [AstronomicalCalendar] documentation
 * before using this code.
 *
 * I would like to thank [Rabbi Yaakov Shakow](https://www.worldcat.org/search?q=au%3AShakow%2C+Yaakov), the
 * author of Luach Ikvei Hayom who spent a considerable amount of time reviewing, correcting and making suggestions on the
 * documentation in this library.
 * <h2>Disclaimer:</h2> I did my best to get accurate results, but please double-check before relying on these
 * *zmanim* for *halacha lema'aseh*.
 *
 * **Glossary**
 * *Alos* - Dawn. The time when the sun is 16.1&deg; below the eastern geometric horizon before sunrise.
 * Sunrise - Netz/Haneitz
 * Sunset - Shkiah
 * Dusk/Nightfall:  This is the same as *Tzais*.
 * Candle lighting - The time when Shabbos candles are lit. This is usually 18 minutes before sunset.
 * *Chatzos* - Midday/Midnight. The time when the sun is at its highest point in the sky. This is usually 6 hours after *Alos*.
 *
 *
 * @author  Eliyahu Hershfeld 2004 - 2026
 */
open class ZmanimCalendar(
    geoLocation: GeoLocation = GeoLocation(),
    /**
     * Is elevation above sea level calculated for times besides sunrise and sunset. According to Rabbi Dovid Yehuda
     * Bursztyn in his [Zmanim Kehilchasam (second edition published
     * in 2007)](https://www.worldcat.org/oclc/659793988) chapter 2 (pages 186-187) no *zmanim* besides sunrise and sunset should use elevation. However
     * Rabbi Yechiel Avrahom Zilber in the [Birur Halacha Vol. 6](https://hebrewbooks.org/51654) Ch. 58 Pages
     * [&amp;34](https://hebrewbooks.org/pdfpager.aspx?req=51654&amp;pgnum=42) and [&amp;42](https://hebrewbooks.org/pdfpager.aspx?req=51654&amp;pgnum=50) is of the opinion that elevation should be
     * accounted for in *zmanim* calculations. Related to this, Rabbi Yaakov Karp in [Shimush Zekeinim](https://www.worldcat.org/oclc/919472094), Ch. 1, page 17 states that obstructing horizons
     * should be factored into *zmanim* calculations.The setting defaults to false (elevation will not be used for
     * *zmanim* calculations), unless the setting is changed to true in [isUseElevation]. This will
     * impact sunrise and sunset based *zmanim* such as [sunrise], [sunset],
     * [sofZmanShmaGRA], alos based *zmanim* such as [sofZmanShmaMGA72Minutes] that are based on a
     * fixed offset of sunrise or sunset and *zmanim* based on a percentage of the day such as [ComprehensiveZmanimCalendar.sofZmanShmaMGA90MinutesZmanis] that are based on sunrise and sunset. It will not impact
     * *zmanim* that are a degree based offset of sunrise and sunset, such as
     * [ComprehensiveZmanimCalendar.sofZmanShmaMGA16Point1Degrees] or [ComprehensiveZmanimCalendar.sofZmanShmaBaalHatanya].
     *
     * @return if the use of elevation is active
     *
     * @see isUseElevation
     */
    /**
     * Sets whether elevation above sea level is factored into *zmanim* calculations for times besides sunrise and sunset.
     * See [isUseElevation] for more details.
     * @param useElevation set to true to use elevation in *zmanim* calculations
     */
    /**
     * Is elevation factored in for some zmanim (see [isUseElevation] for additional information).
     * @see isUseElevation
     */
    var isUseElevation: Boolean = false,
    /**
     * A method to get the offset in minutes before [sea level sunset][AstronomicalCalendar.seaLevelSunset] which
     * is used in calculating candle lighting time. The default time used is 18 minutes before sea level sunset. Some
     * calendars use 15 minutes, while the custom in Jerusalem is to use a 40 minute offset. Please check the local custom
     * for candle lighting time.
     *
     * @return Returns the currently set candle lighting offset in minutes.
     * @see .candleLighting
     * @see .setCandleLightingOffset
     */
    /**
     * A method to set the offset in minutes before [sea level sunset][AstronomicalCalendar.seaLevelSunset] that is
     * used in calculating candle lighting time. The default time used is 18 minutes before sunset. Some calendars use 15
     * minutes, while the custom in Jerusalem is to use a 40 minute offset.
     *
     * @param candleLightingOffset
     * The candle lighting offset to set in minutes.
     * @see .candleLighting
     * @see .getCandleLightingOffset
     */
    /**
     * The default *Shabbos* candle lighting offset is 18 minutes. This can be changed via the
     * [candleLightingOffset] and retrieved by the [candleLightingOffset].
     */
    var candleLightingOffset: Double = 18.0,
    localDate: LocalDate = Clock.System.todayIn(geoLocation.timeZone),
) : AstronomicalCalendar(geoLocation, localDate) {

    /**
     * Whether [chatzosHayom] and [chatzosHalayla] are the transits of the sun, the default, or the middle of the day and of
     * the night between sea level sunrise and sunset. The two differ by a few seconds. The transit is also used on the
     * polar days that have no sunrise or sunset.
     */
    var isUseAstronomicalChatzos: Boolean = true

    /**
     * Whether the *zmanim* that are a number of *shaos zmaniyos* into the day, such as [sofZmanShmaGRA] and
     * [minchaGedolaGRA], count them in the half of the day before or after [chatzosHayom] rather than in the whole day.
     * It only concerns the days whose middle is *chatzos*: not one from *alos* 16.1° to *tzais* 7.083°. The default is false.
     */
    var isUseAstronomicalChatzosForOtherZmanim: Boolean = false

    /**
     * This method will return [sea level sunrise][seaLevelSunrise] if [isUseElevation] is false (the
     * default), or elevation adjusted [AstronomicalCalendar.getSunrise] if it is true. This allows relevant *zmanim*
     * in this and extending classes (such as the [ComprehensiveZmanimCalendar]) to automatically adjust to the elevation setting.
     *
     * @return [seaLevelSunrise] if [isUseElevation] is false (the default), or elevation adjusted
     * [AstronomicalCalendar.getSunrise] if it is true.
     * @see com.kosherjava.zmanim.AstronomicalCalendar.getSunrise
     */
    val elevationAdjustedSunrise: Instant?
        get() = if (isUseElevation) super.sunrise else seaLevelSunrise

    /**
     * This method will return [sea level sunrise][seaLevelSunrise] if [isUseElevation] is false (the default),
     * or elevation adjusted [AstronomicalCalendar.getSunrise] if it is true. This allows relevant *zmanim*
     * in this and extending classes (such as the [ComprehensiveZmanimCalendar]) to automatically adjust to the elevation setting.
     *
     * @return [seaLevelSunset] if [isUseElevation] is false (the default), or elevation adjusted
     * [AstronomicalCalendar.getSunset] if it is true.
     * @see com.kosherjava.zmanim.AstronomicalCalendar.getSunset
     */
    val elevationAdjustedSunset: Instant?
        get() = if (isUseElevation) super.sunset else seaLevelSunset

    /**
     * A method that returns *tzais* (nightfall) when the sun is [8.5˚][ZENITH_8_POINT_5] below the
     * [geometric horizon][AstronomicalCalendar.GEOMETRIC_ZENITH] (90) after [sunset][sunset], a time that Rabbi Meir
     * Posen in his the *[Ohr Meir](https://www.worldcat.org/oclc/29283612)* calculated that 3 small
     * stars are visible, which is later than the required 3 medium stars. See the [ZENITH_8_POINT_5] constant.
     *
     * @see ZENITH_8_POINT_5
     *
     *
     * @return The `Date` of nightfall. If the calculation can't be computed such as northern and southern
     * locations even south of the Arctic Circle and north of the Antarctic Circle where the sun may not reach
     * low enough below the horizon for this calculation, a null will be returned. See detailed explanation on
     * top of the [AstronomicalCalendar] documentation.
     * @see ZENITH_8_POINT_5
     * ComprehensiveZmanimCalendar.tzaisGeonim8Point5Degrees
     */
    val tzaisGeonim8Point5Degrees: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.TZAIS,
                8.5F.degrees,
                UsesElevation.ALWAYS,
                supportingAuthorities = listOf(ZmanAuthority.POSEN)
            )
        ) {
            getSunsetOffsetByDegrees(ZENITH_8_POINT_5)
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("tzaisGeonim8Point5Degrees"))
    val tzais: Zman.DateBased get() = tzaisGeonim8Point5Degrees

    /**
     * Returns *alos* (dawn) based on the time when the sun is [16.1˚][ZENITH_16_POINT_1] below the
     * eastern [geometric horizon][AstronomicalCalendar.GEOMETRIC_ZENITH] before [sunrise]. This is based on the
     * calculation that the time between dawn and sunrise (and sunset to nightfall) is 72 minutes, the time that is
     * takes to walk 4 *mil* at 18 minutes a mil (*[Rambam](https://en.wikipedia.org/wiki/Maimonides)* and others). The sun's position at 72 minutes before [sunrise] in Jerusalem
     * on the [around the equinox /
 * equilux](https://kosherjava.com/2022/01/12/equinox-vs-equilux-zmanim-calculations/) is 16.1 below [AstronomicalCalendar.GEOMETRIC_ZENITH].
     *
     * @see ZENITH_16_POINT_1
     *
     * @see ComprehensiveZmanimCalendar.alos16Point1Degrees
     * @return The `Date` of dawn. If the calculation can't be computed such as northern and southern
     * locations even south of the Arctic Circle and north of the Antarctic Circle where the sun may not reach
     * low enough below the horizon for this calculation, a null will be returned. See detailed explanation on
     * top of the [AstronomicalCalendar] documentation.
     */
    val alos16Point1Degrees: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.ALOS,
                16.1F.degrees,
                UsesElevation.ALWAYS
            )
        ) {
            getSunriseOffsetByDegrees(ZENITH_16_POINT_1)
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("alos16Point1Degrees"))
    val alosHashachar: Zman.DateBased get() = alos16Point1Degrees

    /**
     * Method to return *alos* (dawn) calculated using 72 minutes before [sunrise] or
     * [sea level sunrise][seaLevelSunrise] (depending on the [isUseElevation] setting). This time
     * is based on the time to walk the distance of 4 *Mil* at 18 minutes a *Mil*. The 72 minute time (but
     * not the concept of fixed minutes) is based on the opinion that the time of the *Neshef* (twilight between
     * dawn and sunrise) does not vary by the time of year or location but depends on the time it takes to walk the
     * distance of 4 *Mil*.
     *
     * @return the `Date` representing the time. If the calculation can't be computed such as in the Arctic
     * Circle where there is at least one day a year where the sun does not rise, and one where it does not set,
     * a null will be returned. See detailed explanation on top of the [AstronomicalCalendar]
     * documentation.
     */
    val alos72Minutes: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.ALOS,
                ZmanCalculationMethod.Relationship(ZmanType.ALOS occurs 72.minutes before ZmanType.HANAITZ),
                UsesElevation.NEVER,
            )
        ) {
            getTimeOffset(elevationAdjustedSunrise, (-72).minutes)
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("alos72Minutes"))
    val alos72: Zman.DateBased get() = alos72Minutes

    /**
     * This method returns *chatzos* (midday) following most opinions that *chatzos* is the midpoint
     * between [sea level sunrise][seaLevelSunrise] and [sea level sunset][seaLevelSunset]. A day
     * starting at *alos* and ending at *tzais* using the same time or degree offset will also return
     * the same time. The returned value is identical to [sunTransit]. In reality due to lengthening or
     * shortening of day, this is not necessarily the exact midpoint of the day, but it is very close.
     *
     * @see AstronomicalCalendar.getSunTransit
     * @return the `Date` of chatzos. If the calculation can't be computed such as in the Arctic Circle
     * where there is at least one day where the sun does not rise, and one where it does not set, a null will
     * be returned. See detailed explanation on top of the [AstronomicalCalendar] documentation.
     */
    val chatzosHayom: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.CHATZOS_HAYOM,
                ZmanAuthority.Unanimous,
                UsesElevation.NEVER
            )
        ) {
            chatzosHayomInstant
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("chatzosHayom"))
    val chatzos: Zman.DateBased get() = chatzosHayom

    /** [chatzosHayom], without the documentation: other *zmanim* depend on it. */
    internal val chatzosHayomInstant: Instant?
        get() = if (isUseAstronomicalChatzos) sunTransit else getChatzos(seaLevelSunrise, seaLevelSunset) ?: sunTransit

    /**
     * *Chatzos* as the middle of the day from [sea level sunrise][seaLevelSunrise] to [sea level sunset][seaLevelSunset],
     * whatever [isUseAstronomicalChatzos] is, or null on the polar days that miss one of them.
     */
    val chatzosHayomAsHalfDay: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.CHATZOS_HAYOM,
                ZmanCalculationMethod.DayDefinition.SUNRISE_TO_SUNSET,
                UsesElevation.NEVER,
            )
        ) {
            getChatzos(seaLevelSunrise, seaLevelSunset)
        }

    /**
     * *Chatzos halayla*, midnight at the end of [localDate]: it usually occurs after 12:00 AM, on the next civil date. It is
     * [solar midnight][solarMidnight], or the middle of the night from [sea level sunset][seaLevelSunset] to the next sea
     * level sunrise if [isUseAstronomicalChatzos] is false.
     */
    val chatzosHalayla: Zman.DateBased
        get() = Zman.DateBased(ZmanDefinition(ZmanType.CHATZOS_HALAYLAH, ZmanAuthority.Unanimous)) {
            chatzosHalaylaInstant
        }

    internal val chatzosHalaylaInstant: Instant?
        get() = if (isUseAstronomicalChatzos) solarMidnight
        else getChatzos(seaLevelSunset, seaLevelSunriseOn(localDate.plus(1, DateTimeUnit.DAY))) ?: solarMidnight

    /** The middle of the day, or of the night, from [begin] to [end]. */
    fun getChatzos(begin: Instant?, end: Instant?): Instant? = getSunTransit(begin, end)

    /**
     * A generic method for calculating the latest *zman krias shema* (time to recite shema in the morning)
     * that is 3 * *shaos zmaniyos* (temporal hours) after the start of the day, calculated using the start and
     * end of the day passed to this method.
     * The time from the start of day to the end of day are divided into 12 *shaos zmaniyos* (temporal hours),
     * and the latest *zman krias shema* is calculated as 3 of those *shaos zmaniyos* after the beginning of
     * the day. As an example, passing [sunrise] and [sunset][sunset] or [sea level sunrise][seaLevelSunrise] and [sea level sunset][seaLevelSunset] (depending on the [isUseElevation]
     * elevation setting) to this method will return *sof zman krias shema* according to the opinion of the
     * *[GRA](https://en.wikipedia.org/wiki/Vilna_Gaon)*.
     *
     * @param startOfDay
     * the start of day for calculating *zman krias shema*. This can be sunrise or any *alos* passed
     * to this method.
     * @param endOfDay
     * the end of day for calculating *zman krias shema*. This can be sunset or any *tzais* passed to
     * this method.
     * @return the `Date` of the latest *zman shema* based on the start and end of day times passed to this
     * method. If the calculation can't be computed such as in the Arctic Circle where there is at least one day
     * a year where the sun does not rise, and one where it does not set, a null will be returned. See detailed
     * explanation on top of the [AstronomicalCalendar] documentation.
     *
     * @param synchronous whether the day starts and ends at the same offset from sunrise and sunset, so that its middle is
     * *chatzos*. If it does and [isUseAstronomicalChatzosForOtherZmanim] is set, only the half of the day from or to
     * [chatzosHayom] counts.
     */
    fun getSofZmanShma(startOfDay: Instant?, endOfDay: Instant?, synchronous: Boolean = false): Instant? =
        if (isUseAstronomicalChatzosForOtherZmanim && synchronous) getHalfDayBasedZman(startOfDay, chatzosHayomInstant, 3.0)
        else getShaahZmanisBasedZman(startOfDay, endOfDay, 3.0)

    /**
     * This method returns the latest *zman krias shema* (time to recite shema in the morning) that is 3 *
     * [*shaos zmaniyos*][shaahZmanisGRA] (solar hours) after [sunrise] or
     * [sea level sunrise][seaLevelSunrise] (depending on the [isUseElevation] setting), according
     * to the [GRA](https://en.wikipedia.org/wiki/Vilna_Gaon).
     * The day is calculated from [sea level sunrise][seaLevelSunrise] to [sea level][seaLevelSunrise] or [sunrise] to [sunset][sunset] (depending on the [isUseElevation]
     * setting).
     *
     * @see sofZmanShma
     * @see shaahZmanisGRA
     * @see .isUseElevation
     * @see ComprehensiveZmanimCalendar.sofZmanShmaBaalHatanya
     * @return the `Date` of the latest *zman shema* according to the GRA. If the calculation can't be
     * computed such as in the Arctic Circle where there is at least one day a year where the sun does not rise,
     * and one where it does not set, a null will be returned. See the detailed explanation on top of the [] documentation.
     */
    val sofZmanShmaGRA: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.SOF_ZMAN_KRIAS_SHEMA,
                ZmanCalculationMethod.DayDefinition.SUNRISE_TO_SUNSET,
                UsesElevation.IF_SET,
                listOf(ZmanAuthority.GRA)
            )
        ) {
            getSofZmanShma(elevationAdjustedSunrise, elevationAdjustedSunset, synchronous = true)
        }

    /**
     * This method returns the latest *zman krias shema* (time to recite shema in the morning) that is 3 *
     * [*shaos zmaniyos*][shaahZmanis72Minutes] (solar hours) after [alos72Minutes], according to the
     * [Magen Avraham (MGA)](https://en.wikipedia.org/wiki/Avraham_Gombinern). The day is calculated
     * from 72 minutes before [sea level sunrise][seaLevelSunrise] to 72 minutes after [seaLevelSunrise] or from 72 minutes before [sunrise] to [sunset][sunset] (depending on the [isUseElevation] setting).
     *
     * @return the `Date` of the latest *zman shema*. If the calculation can't be computed such as in
     * the Arctic Circle where there is at least one day a year where the sun does not rise, and one where it
     * does not set, a null will be returned. See detailed explanation on top of the
     * [AstronomicalCalendar] documentation.
     * @see sofZmanShma
     * @see ComprehensiveZmanimCalendar.shaahZmanis72Minutes
     * @see ComprehensiveZmanimCalendar.alos72Minutes
     * @see ComprehensiveZmanimCalendar.sofZmanShmaMGA72Minutes
     */
    val sofZmanShmaMGA72Minutes: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.SOF_ZMAN_KRIAS_SHEMA,
                ZmanCalculationMethod.DayDefinition.dawnToDusk(ZmanCalculationMethod.FixedDuration._72),
                UsesElevation.IF_SET,
            )
        ) {
            getSofZmanShma(
                getTimeOffset(elevationAdjustedSunrise, (-72).minutes),
                getTimeOffset(elevationAdjustedSunset, 72.minutes),
                synchronous = true,
            )
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("sofZmanShmaMGA72Minutes"))
    val sofZmanShmaMGA: Zman.DateBased get() = sofZmanShmaMGA72Minutes

    /**
     * This method returns the *tzais* (nightfall) based on the opinion of *Rabbeinu Tam* that
     * *tzais hakochavim* is calculated as 72 minutes, the time it takes to walk 4 *Mil* at 18 minutes
     * a *Mil*. According to the [Machtzis Hashekel](https://en.wikipedia.org/wiki/Samuel_Loew) in
     * Orach Chaim 235:3, the [Pri Megadim](https://en.wikipedia.org/wiki/Joseph_ben_Meir_Teomim) in Orach
     * Chaim 261:2 (see the Biur Halacha) and others (see Hazmanim Bahalacha 17:3 and 17:5) the 72 minutes are standard
     * clock minutes any time of the year in any location. Depending on the [isUseElevation] setting) a 72
     * minute offset from  either [sunset][sunset] or [sea level sunset][seaLevelSunset] is used.
     *
     * @see ComprehensiveZmanimCalendar.tzais16Point1Degrees
     * @return the `Date` representing 72 minutes after sunset. If the calculation can't be
     * computed such as in the Arctic Circle where there is at least one day a year where the sun does not rise,
     * and one where it does not set, a null will be returned See detailed explanation on top of the
     * [AstronomicalCalendar] documentation.
     */
    val tzais72Minutes: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.TZAIS,
                ZmanCalculationMethod.Relationship(ZmanType.TZAIS occurs 72.minutes after ZmanType.SHKIAH),
                UsesElevation.IF_SET,
                supportingAuthorities = listOf(
                    ZmanAuthority.MACHATZIS_HASHEKEL,
                    ZmanAuthority.PRI_MEGADIM,
                    ZmanAuthority.RABEINU_TAM
                ),
            )
        ) {
            getTimeOffset(elevationAdjustedSunset, 72.minutes)
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("tzais72Minutes"))
    val tzais72: Zman.DateBased get() = tzais72Minutes

    /**
     * A method to return candle lighting time, calculated as [.getCandleLightingOffset] minutes before
     * [sea level sunset][seaLevelSunset]. This will return the time for any day of the week, since it can be
     * used to calculate candle lighting time for *Yom Tov* (mid-week holidays) as well. Elevation adjustments
     * are intentionally not performed by this method, but you can calculate it by passing the elevation adjusted sunset
     * to [.getTimeOffset].
     *
     * @return candle lighting time. If the calculation can't be computed such as in the Arctic Circle where there is at
     * least one day a year where the sun does not rise, and one where it does not set, a null will be returned.
     * See detailed explanation on top of the [AstronomicalCalendar] documentation.
     *
     * @see .seaLevelSunset
     * @see .getCandleLightingOffset
     * @see .setCandleLightingOffset
     */
    val candleLighting: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.CANDLE_LIGHTING,
                ZmanCalculationMethod.Relationship(ZmanType.CANDLE_LIGHTING occurs candleLightingOffset.minutes before ZmanType.SHKIAH),
                UsesElevation.NEVER,
            )
        ) {
            getPlagHaminchaGRAIfBeforePlagHaminchaGRA(getTimeOffset(seaLevelSunset, minutesOf(-candleLightingOffset)))
        }

    /**
     * A generic method for calculating the latest *zman tfilah* (time to recite the morning prayers)
     * that is 4 * *shaos zmaniyos* (temporal hours) after the start of the day, calculated using the start and
     * end of the day passed to this method.
     * The time from the start of day to the end of day are divided into 12 *shaos zmaniyos* (temporal hours),
     * and *sof zman tfila* is calculated as 4 of those *shaos zmaniyos* after the beginning of the day.
     * As an example, passing [sunrise] and [sunset][sunset] or [sea level sunrise][seaLevelSunrise] and [sea level sunset][seaLevelSunset] (depending on the [isUseElevation]
     * elevation setting) to this method will return *zman tfilah* according to the opinion of the *[GRA](https://en.wikipedia.org/wiki/Vilna_Gaon)*.
     *
     * @param startOfDay
     * the start of day for calculating *zman tfilah*. This can be sunrise or any *alos* passed
     * to this method.
     * @param endOfDay
     * the end of day for calculating *zman tfilah*. This can be sunset or any *tzais* passed
     * to this method.
     * @return the `Date` of the latest *zman tfilah* based on the start and end of day times passed
     * to this method. If the calculation can't be computed such as in the Arctic Circle where there is at least
     * one day a year where the sun does not rise, and one where it does not set, a null will be returned. See
     * detailed explanation on top of the [AstronomicalCalendar] documentation.
     *
     * @param synchronous whether the day starts and ends at the same offset from sunrise and sunset, so that its middle is
     * *chatzos*. If it does and [isUseAstronomicalChatzosForOtherZmanim] is set, only the half of the day from or to
     * [chatzosHayom] counts.
     */
    fun getSofZmanTfila(startOfDay: Instant?, endOfDay: Instant?, synchronous: Boolean = false): Instant? =
        if (isUseAstronomicalChatzosForOtherZmanim && synchronous) getHalfDayBasedZman(startOfDay, chatzosHayomInstant, 4.0)
        else getShaahZmanisBasedZman(startOfDay, endOfDay, 4.0)

    /**
     * This method returns the latest *zman tfila* (time to recite shema in the morning) that is 4 *
     * [*shaos zmaniyos* ][shaahZmanisGRA](solar hours) after [sunrise] or
     * [sea level sunrise][seaLevelSunrise] (depending on the [isUseElevation] setting), according
     * to the [GRA](https://en.wikipedia.org/wiki/Vilna_Gaon).
     * The day is calculated from [sea level sunrise][seaLevelSunrise] to [sea level][seaLevelSunrise] or [sunrise] to [sunset][sunset] (depending on the [isUseElevation]
     * setting).
     *
     * @see sofZmanTfila
     * @see shaahZmanisGRA
     * @see ComprehensiveZmanimCalendar.sofZmanTfilaBaalHatanya
     * @return the `Date` of the latest *zman tfilah*. If the calculation can't be computed such as in
     * the Arctic Circle where there is at least one day a year where the sun does not rise, and one where it
     * does not set, a null will be returned. See detailed explanation on top of the [AstronomicalCalendar]
     * documentation.
     */
    val sofZmanTfilaGRA: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.SOF_ZMAN_TEFILLAH,
                ZmanCalculationMethod.DayDefinition.SUNRISE_TO_SUNSET,
                UsesElevation.IF_SET,
                listOf(ZmanAuthority.GRA)
            )
        ) {
            getSofZmanTfila(elevationAdjustedSunrise, elevationAdjustedSunset, synchronous = true)
        }

    /**
     * This method returns the latest *zman tfila* (time to recite shema in the morning) that is 4 *
     * [*shaos zmaniyos*][shaahZmanis72Minutes] (solar hours) after [alos72Minutes], according to the
     * *[Magen Avraham (MGA)](https://en.wikipedia.org/wiki/Avraham_Gombinern)*. The day is calculated
     * from 72 minutes before [sea level sunrise][seaLevelSunrise] to 72 minutes after [seaLevelSunrise] or from 72 minutes before [sunrise] to [sunset][sunset] (depending on the [isUseElevation] setting).
     *
     * @return the `Date` of the latest *zman tfila*. If the calculation can't be computed such as in
     * the Arctic Circle where there is at least one day a year where the sun does not rise, and one where it
     * does not set), a null will be returned. See detailed explanation on top of the [AstronomicalCalendar]
     * documentation.
     * @see sofZmanTfila
     * @see shaahZmanis72Minutes
     * @see alos72Minutes
     */
    val sofZmanTfilaMGA72Minutes: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.SOF_ZMAN_TEFILLAH,
                ZmanCalculationMethod.DayDefinition.dawnToDusk(ZmanCalculationMethod.FixedDuration._72),
                UsesElevation.IF_SET,
            )
        ) {
            getSofZmanTfila(
                getTimeOffset(elevationAdjustedSunrise, (-72).minutes),
                getTimeOffset(elevationAdjustedSunset, 72.minutes),
                synchronous = true,
            )
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("sofZmanTfilaMGA72Minutes"))
    val sofZmanTfilaMGA: Zman.DateBased get() = sofZmanTfilaMGA72Minutes

    /**
     * A generic method for calculating the latest *mincha gedola* (the earliest time to recite the mincha  prayers)
     * that is 6.5 * *shaos zmaniyos* (temporal hours) after the start of the day, calculated using the start and end
     * of the day passed to this method.
     * The time from the start of day to the end of day are divided into 12 *shaos zmaniyos* (temporal hours), and
     * *mincha gedola* is calculated as 6.5 of those *shaos zmaniyos* after the beginning of the day. As an
     * example, passing [sunrise] and [sunset][sunset] or [sea level][seaLevelSunrise] and [sea level sunset][seaLevelSunset] (depending on the [isUseElevation] elevation
     * setting) to this method will return *mincha gedola* according to the opinion of the
     * *[GRA](https://en.wikipedia.org/wiki/Vilna_Gaon)*.
     *
     * @param startOfDay
     * the start of day for calculating *Mincha gedola*. This can be sunrise or any *alos* passed
     * to this method.
     * @param endOfDay
     * the end of day for calculating *Mincha gedola*. This can be sunset or any *tzais* passed
     * to this method.
     * @return the `Date` of the time of *Mincha gedola* based on the start and end of day times
     * passed to this method. If the calculation can't be computed such as in the Arctic Circle where there is
     * at least one day a year where the sun does not rise, and one where it does not set, a null will be
     * returned. See detailed explanation on top of the [AstronomicalCalendar] documentation.
     *
     * @param synchronous whether the day starts and ends at the same offset from sunrise and sunset, so that its middle is
     * *chatzos*. If it does and [isUseAstronomicalChatzosForOtherZmanim] is set, only the half of the day from or to
     * [chatzosHayom] counts.
     */
    fun getMinchaGedola(startOfDay: Instant?, endOfDay: Instant?, synchronous: Boolean = false): Instant? =
        if (isUseAstronomicalChatzosForOtherZmanim && synchronous) getHalfDayBasedZman(chatzosHayomInstant, endOfDay, 0.5)
        else getShaahZmanisBasedZman(startOfDay, endOfDay, 6.5)

    /**
     * This method returns the latest *mincha gedola*,the earliest time one can pray *mincha* that is 6.5 *
     * [*shaos zmaniyos*][shaahZmanisGRA] (solar hours) after [sunrise] or
     * [sea level sunrise][seaLevelSunrise] (depending on the [isUseElevation] setting), according
     * to the *[GRA](https://en.wikipedia.org/wiki/Vilna_Gaon)*. *Mincha gedola* is the earliest
     * time one can pray *mincha*. The Ramba"m is of the opinion that it is better to delay *mincha* until
     * [*mincha ketana*][.minchaKetanaGRA] while the *Ra"sh, Tur, GRA* and others are of the
     * opinion that *mincha* can be prayed *lechatchila* starting at *mincha gedola*.
     * The day is calculated from [sea level sunrise][seaLevelSunrise] to [sea level][seaLevelSunrise] or [sunrise] to [sunset][sunset] (depending on the [isUseElevation]
     * setting).
     *
     * @see .minchaGedolaGRA
     * @see shaahZmanisGRA
     * @see .minchaKetanaGRA
     * @see ComprehensiveZmanimCalendar.minchaGedolaBaalHatanya
     * @return the `Date` of the time of mincha gedola. If the calculation can't be computed such as in the
     * Arctic Circle where there is at least one day a year where the sun does not rise, and one where it does
     * not set, a null will be returned. See detailed explanation on top of the [AstronomicalCalendar]
     * documentation.
     */
    val minchaGedolaGRA: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.MINCHA_GEDOLAH,
                ZmanCalculationMethod.DayDefinition.SUNRISE_TO_SUNSET,
                UsesElevation.IF_SET,
                listOf(ZmanAuthority.GRA)
            )
        ) {
            getMinchaGedola(elevationAdjustedSunrise, elevationAdjustedSunset, synchronous = true)
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("minchaGedolaGRA"))
    val minchaGedola: Zman.DateBased get() = minchaGedolaGRA

    /**
     * A generic method for calculating *samuch lemincha ketana*, / near *mincha ketana* time that is half
     * an hour before [.minchaKetanaGRA]  or 9 * *shaos zmaniyos* (temporal hours) after the
     * start of the day, calculated using the start and end of the day passed to this method.
     * The time from the start of day to the end of day are divided into 12 *shaos zmaniyos* (temporal hours), and
     * *samuch lemincha ketana* is calculated as 9 of those *shaos zmaniyos* after the beginning of the day.
     * For example, passing [sunrise] and [sunset][sunset] or [sea][seaLevelSunrise] and [sea level sunset][seaLevelSunset] (depending on the [isUseElevation] elevation
     * setting) to this method will return *samuch lemincha ketana* according to the opinion of the
     * [GRA](https://en.wikipedia.org/wiki/Vilna_Gaon).
     *
     * @param startOfDay
     * the start of day for calculating *samuch lemincha ketana*. This can be sunrise or any *alos*
     * passed to to this method.
     * @param endOfDay
     * the end of day for calculating *samuch lemincha ketana*. This can be sunset or any *tzais*
     * passed to this method.
     * @return the `Date` of the time of *Mincha ketana* based on the start and end of day times
     * passed to this method. If the calculation can't be computed such as in the Arctic Circle where there is
     * at least one day a year where the sun does not rise, and one where it does not set, a null will be
     * returned. See detailed explanation on top of the [AstronomicalCalendar] documentation.
     *
     * @see ComprehensiveZmanimCalendar.samuchLeMinchaKetanaGRA
     * @see ComprehensiveZmanimCalendar.samuchLeMinchaKetana16Point1Degrees
     * @see ComprehensiveZmanimCalendar.samuchLeMinchaKetana72Minutes
     *
     * @param synchronous whether the day starts and ends at the same offset from sunrise and sunset, so that its middle is
     * *chatzos*. If it does and [isUseAstronomicalChatzosForOtherZmanim] is set, only the half of the day from or to
     * [chatzosHayom] counts.
     */
    fun getSamuchLeMinchaKetana(startOfDay: Instant?, endOfDay: Instant?, synchronous: Boolean = false): Instant? =
        if (isUseAstronomicalChatzosForOtherZmanim && synchronous) getHalfDayBasedZman(chatzosHayomInstant, endOfDay, 3.0)
        else getShaahZmanisBasedZman(startOfDay, endOfDay, 9.0)

    /**
     * A generic method for calculating *mincha ketana*, (the preferred time to recite the mincha prayers in
     * the opinion of the *[Rambam](https://en.wikipedia.org/wiki/Maimonides)* and others) that is
     * 9.5 * *shaos zmaniyos* (temporal hours) after the start of the day, calculated using the start and end
     * of the day passed to this method.
     * The time from the start of day to the end of day are divided into 12 *shaos zmaniyos* (temporal hours), and
     * *mincha ketana* is calculated as 9.5 of those *shaos zmaniyos* after the beginning of the day. As an
     * example, passing [sunrise] and [sunset][sunset] or [sea][seaLevelSunrise] and [sea level sunset][seaLevelSunset] (depending on the [isUseElevation]
     * elevation setting) to this method will return *mincha ketana* according to the opinion of the
     * [GRA](https://en.wikipedia.org/wiki/Vilna_Gaon).
     *
     * @param startOfDay
     * the start of day for calculating *Mincha ketana*. This can be sunrise or any *alos* passed
     * to this method.
     * @param endOfDay
     * the end of day for calculating *Mincha ketana*. This can be sunset or any *tzais* passed to
     * this method.
     * @return the `Date` of the time of *Mincha ketana* based on the start and end of day times
     * passed to this method. If the calculation can't be computed such as in the Arctic Circle where there is
     * at least one day a year where the sun does not rise, and one where it does not set, a null will be
     * returned. See detailed explanation on top of the [AstronomicalCalendar] documentation.
     *
     * @param synchronous whether the day starts and ends at the same offset from sunrise and sunset, so that its middle is
     * *chatzos*. If it does and [isUseAstronomicalChatzosForOtherZmanim] is set, only the half of the day from or to
     * [chatzosHayom] counts.
     */
    fun getMinchaKetana(startOfDay: Instant?, endOfDay: Instant?, synchronous: Boolean = false): Instant? =
        if (isUseAstronomicalChatzosForOtherZmanim && synchronous) getHalfDayBasedZman(chatzosHayomInstant, endOfDay, 3.5)
        else getShaahZmanisBasedZman(startOfDay, endOfDay, 9.5)

    /**
     * This method returns *mincha ketana*,the preferred earliest time to pray *mincha* in the
     * opinion of the *[Rambam](https://en.wikipedia.org/wiki/Maimonides)* and others, that is 9.5
     * * [*shaos zmaniyos*][shaahZmanisGRA] (solar hours) after [sunrise] or
     * [sea level sunrise][seaLevelSunrise] (depending on the [isUseElevation] setting), according
     * to the [GRA](https://en.wikipedia.org/wiki/Vilna_Gaon). For more information on this see the
     * documentation on [*mincha gedola*][.minchaGedolaGRA].
     * The day is calculated from [sea level sunrise][seaLevelSunrise] to [sea level][seaLevelSunrise] or [sunrise] to [sunset][sunset] (depending on the [isUseElevation]
     * setting.
     *
     * @see .minchaKetanaGRA
     * @see shaahZmanisGRA
     * @see .minchaGedolaGRA
     * @see ComprehensiveZmanimCalendar.minchaKetanaBaalHatanya
     * @return the `Date` of the time of mincha ketana. If the calculation can't be computed such as in the
     * Arctic Circle where there is at least one day a year where the sun does not rise, and one where it does
     * not set, a null will be returned. See detailed explanation on top of the [AstronomicalCalendar]
     * documentation.
     */
    val minchaKetanaGRA: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.MINCHA_KETANAH,
                ZmanCalculationMethod.DayDefinition.SUNRISE_TO_SUNSET,
                UsesElevation.IF_SET,
                listOf(ZmanAuthority.GRA)
            )
        ) {
            getMinchaKetana(elevationAdjustedSunrise, elevationAdjustedSunset, synchronous = true)
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("minchaKetanaGRA"))
    val minchaKetana: Zman.DateBased get() = minchaKetanaGRA

    /**
     * A generic method for calculating *plag hamincha* (the earliest time that Shabbos can be started) that is
     * 10.75 hours after the start of the day, (or 1.25 hours before the end of the day) based on the start and end of
     * the day passed to the method.
     * The time from the start of day to the end of day are divided into 12 *shaos zmaniyos* (temporal hours), and
     * *plag hamincha* is calculated as 10.75 of those *shaos zmaniyos* after the beginning of the day. As an
     * example, passing [sunrise] and [sunset][sunset] or [sea level][seaLevelSunrise] and [sea level sunset][seaLevelSunset] (depending on the [isUseElevation] elevation
     * setting) to this method will return *plag mincha* according to the opinion of the
     * *[GRA](https://en.wikipedia.org/wiki/Vilna_Gaon)*.
     *
     * @param startOfDay
     * the start of day for calculating plag. This can be sunrise or any *alos* passed to this method.
     * @param endOfDay
     * the end of day for calculating plag. This can be sunset or any *tzais* passed to this method.
     * @return the `Date` of the time of *plag hamincha* based on the start and end of day times
     * passed to this method. If the calculation can't be computed such as in the Arctic Circle where there is
     * at least one day a year where the sun does not rise, and one where it does not set, a null will be
     * returned. See detailed explanation on top of the [AstronomicalCalendar] documentation.
     *
     * @param synchronous whether the day starts and ends at the same offset from sunrise and sunset, so that its middle is
     * *chatzos*. If it does and [isUseAstronomicalChatzosForOtherZmanim] is set, only the half of the day from or to
     * [chatzosHayom] counts.
     */
    fun getPlagHamincha(startOfDay: Instant?, endOfDay: Instant?, synchronous: Boolean = false): Instant? =
        if (isUseAstronomicalChatzosForOtherZmanim && synchronous) getHalfDayBasedZman(chatzosHayomInstant, endOfDay, 4.75)
        else getShaahZmanisBasedZman(startOfDay, endOfDay, 10.75)

    /**
     * This method returns *plag hamincha*, that is 10.75 * [*shaos zmaniyos*][shaahZmanisGRA]
     * (solar hours) after [sunrise] or [sea level sunrise][seaLevelSunrise] (depending on
     * the [isUseElevation] setting), according to the *[GRA](https://en.wikipedia.org/wiki/Vilna_Gaon)*. Plag hamincha is the earliest time that *Shabbos* can be started.
     * The day is calculated from [sea level sunrise][seaLevelSunrise] to [sea level][seaLevelSunrise] or [sunrise] to [sunset][sunset] (depending on the [isUseElevation]
     *
     * @see .plagHaminchaGRA
     * @see ComprehensiveZmanimCalendar.plagHaminchaBaalHatanya
     * @return the `Date` of the time of *plag hamincha*. If the calculation can't be computed such as
     * in the Arctic Circle where there is at least one day a year where the sun does not rise, and one where it
     * does not set, a null will be returned. See detailed explanation on top of the
     * [AstronomicalCalendar] documentation.
     */
    val plagHaminchaGRA: Zman.DateBased
        get() = Zman.DateBased(
            ZmanDefinition(
                ZmanType.PLAG_HAMINCHA,
                ZmanCalculationMethod.DayDefinition.SUNRISE_TO_SUNSET,
                UsesElevation.IF_SET,
                listOf(ZmanAuthority.GRA)
            )
        ) {
            plagHaminchaGRAInstant
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("plagHaminchaGRA"))
    val plagHamincha: Zman.DateBased get() = plagHaminchaGRA

    /**
     * A method that returns a *shaah zmanis* ([temporal hour][temporalHour]) according to
     * the opinion of the *[GRA](https://en.wikipedia.org/wiki/Vilna_Gaon)*. This calculation divides
     * the day based on the opinion of the *GRA* that the day runs from [sea level sunrise][seaLevelSunrise] to [sea level sunset][seaLevelSunset] or [sunrise] to
     * [sunset] (depending on the [isUseElevation] setting). The day is split into 12 equal
     * parts with each one being a *shaah zmanis*. This method is similar to [temporalHour], but can
     * account for elevation.
     *
     * @return the `long` millisecond length of a *shaah zmanis* calculated from sunrise to sunset.
     * If the calculation can't be computed such as in the Arctic Circle where there is at least one day a year
     * where the sun does not rise, and one where it does not set, [Long.MIN_VALUE] will be returned. See
     * detailed explanation on top of the [AstronomicalCalendar] documentation.
     * @see .temporalHour
     * @see seaLevelSunrise
     * @see .seaLevelSunset
     * @see ComprehensiveZmanimCalendar.shaahZmanisBaalHatanya
     */
    val shaahZmanisGRA: Zman.ValueBased
        get() = Zman.ValueBased(
            ZmanDefinition(
                ZmanType.SHAA_ZMANIS,
                ZmanCalculationMethod.DayDefinition.SUNRISE_TO_SUNSET,
                UsesElevation.IF_SET,
                listOf(ZmanAuthority.GRA)
            )
        ) {
            getTemporalHour(elevationAdjustedSunrise, elevationAdjustedSunset)
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("shaahZmanisGRA"))
    val shaahZmanisGra: Zman.ValueBased get() = shaahZmanisGRA

    /**
     * A method that returns a *shaah zmanis* (temporal hour) according to the opinion of the *[Magen Avraham (MGA)](https://en.wikipedia.org/wiki/Avraham_Gombinern)* based on a 72 minutes *alos*
     * and *tzais*. This calculation divides the day that runs from dawn to dusk (for *sof zman krias shema* and
     * *tfila*). Dawn for this calculation is 72 minutes before [sunrise] or [sea level sunrise][seaLevelSunrise] (depending on the [isUseElevation] elevation setting) and dusk is 72 minutes after [sunset] or [sea level sunset][seaLevelSunset] (depending on the [isUseElevation] elevation
     * setting). This day is split into 12 equal parts with each part being a *shaah zmanis*. Alternate methods of calculating
     * a *shaah zmanis* according to the Magen Avraham (MGA) are available in the subclass [ComprehensiveZmanimCalendar].
     *
     * @return the `long` millisecond length of a *shaah zmanis*. If the calculation can't be computed
     * such as in the Arctic Circle where there is at least one day a year where the sun does not rise, and one
     * where it does not set, [Long.MIN_VALUE] will be returned. See detailed explanation on top of the
     * [AstronomicalCalendar] documentation.
     */
    val shaahZmanis72Minutes: Zman.ValueBased
        get() = Zman.ValueBased(
            ZmanDefinition(
                ZmanType.SHAA_ZMANIS,
                ZmanCalculationMethod.DayDefinition.dawnToDusk(ZmanCalculationMethod.FixedDuration._72),
                UsesElevation.IF_SET,
                listOf(ZmanAuthority.MGA)
            )
        ) {
            getTemporalHour(
                getTimeOffset(elevationAdjustedSunrise, (-72).minutes),
                getTimeOffset(elevationAdjustedSunset, 72.minutes),
            )
        }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("shaahZmanis72Minutes"))
    val shaahZmanisMGA: Zman.ValueBased get() = shaahZmanis72Minutes

    /**
     * This is a utility method to determine if the current Date (date-time) passed in has a *melacha* (work) prohibition.
     * Since there are many opinions on the time of *tzais*, the *tzais* for the current day has to be passed to this
     * class. Sunset is the classes current day's [elevation adjusted sunset][.getElevationAdjustedSunset] that observes the
     * [isUseElevation] settings. The [JewishCalendar.getInIsrael] will be set by the inIsrael parameter.
     *
     * @param currentTime the current time
     * @param tzais the time of tzais
     * @param inIsrael whether to use Israel holiday scheme or not
     *
     * @return true if *melacha* is prohibited or false if it is not.
     * @throws IllegalStateException if it depends on a sunset or a *tzais* that does not occur, near the poles.
     *
     * @see JewishCalendar.isAssurBemelacha
     * @see JewishCalendar.hasCandleLighting
     * @see JewishCalendar.setInIsrael
     */
    fun isAssurBemelacha(currentTime: Instant, tzais: Instant?, inIsrael: Boolean = false): Boolean {
        val jewishCalendar = JewishCalendar(localDate, inIsrael)
        val needsSunset = jewishCalendar.hasCandleLighting // erev Shabbos, Yom Tov or Yom Tov sheni
        val needsTzais = jewishCalendar.isAssurBemelacha // Shabbos or Yom Tov
        val sunset = if (needsSunset) elevationAdjustedSunset else null
        val isSunsetMissing = needsSunset && sunset == null
        // tzais does not matter once past shkiah on erev Shabbos or Yom Tov
        val isTzaisMissing = needsTzais && tzais == null && (sunset == null || currentTime < sunset)
        check(!isSunsetMissing && !isTzaisMissing) {
            "Whether melacha is prohibited can't be determined: there is no " +
                (if (isSunsetMissing) "sunset" else "tzais") + " on $localDate at this location"
        }
        if (sunset != null && currentTime >= sunset) return true
        return needsTzais && tzais != null && currentTime <= tzais
    }

    @Deprecated("Renamed as in KosherJava", ReplaceWith("isAssurBemelacha(currentTime, tzais, inIsrael)"))
    fun isAssurBemlacha(currentTime: Instant, tzais: Instant, inIsrael: Boolean): Boolean =
        isAssurBemelacha(currentTime, tzais, inIsrael)

    /**
     * A generic utility method for calculating any *shaah zmanis* (temporal hour) based *zman* with the
     * day defined as the start and end of day (or night) and the number of *shaahos zmaniyos* passed to the
     * method. This simplifies the code in other methods such as [.plagHaminchaGRA] and cuts down on
     * code replication. As an example, passing [sunrise] and [sunset][sunset] or [seaLevelSunrise] and [sea level sunset][seaLevelSunset] (depending on the
     * [isUseElevation] elevation setting) and 10.75 hours to this method will return *plag mincha*
     * according to the opinion of the *[GRA](https://en.wikipedia.org/wiki/Vilna_Gaon)*.
     *
     * @param startOfDay
     * the start of day for calculating the *zman*. This can be sunrise or any *alos* passed
     * to this method.
     * @param endOfDay
     * the end of day for calculating the *zman*. This can be sunset or any *tzais* passed to
     * this method.
     * @param hours
     * the number of *shaahos zmaniyos* (temporal hours) to offset from the start of day
     * @return the `Date` of the time of *zman* with the *shaahos zmaniyos* (temporal hours)
     * in the day offset from the start of day passed to this method. If the calculation can't be computed such
     * as in the Arctic Circle where there is at least one day a year where the sun does not rise, and one
     * where it does not set, a null will be  returned. See detailed explanation on top of the [] documentation.
     */
    fun getShaahZmanisBasedZman(startOfDay: Instant?, endOfDay: Instant?, hours: Double): Instant? =
        getTimeOffset(startOfDay, getTemporalHour(startOfDay, endOfDay)?.timesHours(hours))

    /**
     * The latest time to eat *chametz* on *erev Pesach*, 4 *shaos zmaniyos* into the day from [startOfDay] to [endOfDay], or
     * null on any other day. See [getSofZmanTfila] for [synchronous].
     */
    fun getSofZmanAchilasChametz(startOfDay: Instant?, endOfDay: Instant?, synchronous: Boolean = false): Instant? =
        if (isErevPesach) getSofZmanTfila(startOfDay, endOfDay, synchronous) else null

    /**
     * The latest time to burn *chametz* on *erev Pesach*, 5 *shaos zmaniyos* into the day from [startOfDay] to [endOfDay], or
     * null on any other day. See [getSofZmanTfila] for [synchronous].
     */
    fun getSofZmanBiurChametz(startOfDay: Instant?, endOfDay: Instant?, synchronous: Boolean = false): Instant? = when {
        !isErevPesach -> null
        isUseAstronomicalChatzosForOtherZmanim && synchronous -> getHalfDayBasedZman(startOfDay, chatzosHayomInstant, 5.0)
        else -> getShaahZmanisBasedZman(startOfDay, endOfDay, 5.0)
    }

    private val isErevPesach: Boolean get() = JewishCalendar(localDate).isErevPesach

    /**
     * The time [hours] *shaos zmaniyos* into half a day, each being a sixth of the time from [startOfHalfDay] to
     * [endOfHalfDay]: from sunrise or *alos* to *chatzos*, or from *chatzos* to sunset or *tzais*. A negative number of hours
     * counts back from the end of the half day.
     */
    fun getHalfDayBasedZman(startOfHalfDay: Instant?, endOfHalfDay: Instant?, hours: Double): Instant? = getTimeOffset(
        if (hours >= 0) startOfHalfDay else endOfHalfDay,
        getHalfDayBasedShaahZmanis(startOfHalfDay, endOfHalfDay)?.timesHours(hours),
    )

    /** The *shaah zmanis* of half a day: a sixth of the time from [startOfHalfDay] to [endOfHalfDay]. */
    fun getHalfDayBasedShaahZmanis(startOfHalfDay: Instant?, endOfHalfDay: Instant?): Duration? =
        if (startOfHalfDay == null || endOfHalfDay == null) null else (endOfHalfDay - startOfHalfDay) / 6

    /**
     * *Alos* (dawn) or *tzais* (dusk) as a number of [*shaos zmaniyos*][shaahZmanisGRA] before sunrise, for negative [hours],
     * or after sunset, for positive ones. Null for 0, that does not tell which of the two it is.
     */
    fun getZmanisBasedOffset(hours: Double): Instant? {
        if (hours == 0.0) return null
        val sunrise = elevationAdjustedSunrise
        val sunset = elevationAdjustedSunset
        return getTimeOffset(if (hours > 0) sunset else sunrise, getTemporalHour(sunrise, sunset)?.timesHours(hours))
    }

    /**
     * How many *shaos zmaniyos* the sun takes to reach [degrees] below the horizon after sea level sunset, if [sunset] is
     * true, or from there to sea level sunrise. For *alos* and *tzais* of 16.1° in Jerusalem around the equinox, it is 1.2.
     *
     * @return the number of hours, or [Double.MIN_VALUE] if the sun does not rise, set or reach these degrees.
     */
    fun getPercentOfShaahZmanisFromDegrees(degrees: Double, sunset: Boolean): Double {
        val twilight =
            if (sunset) getSunsetOffsetByDegrees(GEOMETRIC_ZENITH + degrees)
            else getSunriseOffsetByDegrees(GEOMETRIC_ZENITH + degrees)
        val rise = seaLevelSunrise?.toEpochMilliseconds() ?: return Double.MIN_VALUE
        val set = seaLevelSunset?.toEpochMilliseconds() ?: return Double.MIN_VALUE
        val twilightMillis = twilight?.toEpochMilliseconds() ?: return Double.MIN_VALUE
        val shaahZmanis = (set - rise) / 12.0
        return (if (sunset) twilightMillis - set else rise - twilightMillis) / shaahZmanis
    }

    /** [zman], or null if it is after sunset, as on a very short winter day near the poles. */
    protected fun nullIfAfterSunset(zman: Instant?): Instant? {
        if (zman == null) return null
        val sunset = elevationAdjustedSunset
        return if (sunset != null && zman > sunset) null else zman
    }

    internal val plagHaminchaGRAInstant: Instant?
        get() = getPlagHamincha(elevationAdjustedSunrise, elevationAdjustedSunset, synchronous = true)

    /** [zman], or [plagHaminchaGRA] if it is before it, as on a very short winter day near the poles. */
    protected fun getPlagHaminchaGRAIfBeforePlagHaminchaGRA(zman: Instant?): Instant? {
        if (zman == null) return null
        val plagHamincha = plagHaminchaGRAInstant
        return if (plagHamincha != null && zman < plagHamincha) plagHamincha else zman
    }

    /** Every *zman* of the class, in no particular order. They are only calculated once their value is read. */
    open val allZmanim: List<Zman.DateBased>
        get() = listOf(
            tzaisGeonim8Point5Degrees,
            alos16Point1Degrees,
            alos72Minutes,
            chatzosHayom,
            chatzosHayomAsHalfDay,
            chatzosHalayla,
            sofZmanShmaGRA,
            sofZmanShmaMGA72Minutes,
            tzais72Minutes,
            candleLighting,
            sofZmanTfilaGRA,
            sofZmanTfilaMGA72Minutes,
            minchaGedolaGRA,
            minchaKetanaGRA,
            plagHaminchaGRA,
        )

    /** Every length of a *shaah zmanis* of the class, in no particular order. */
    open val allShaosZmaniyos: List<Zman.ValueBased>
        get() = listOf(shaahZmanisGRA, shaahZmanis72Minutes)

    override fun copy(): ZmanimCalendar = copySettingsTo(
        ZmanimCalendar(geoLocation.copy(), isUseElevation, candleLightingOffset, localDate)
    ).also { copyChatzosSettingsTo(it) }

    internal fun copyChatzosSettingsTo(other: ZmanimCalendar) {
        other.isUseAstronomicalChatzos = isUseAstronomicalChatzos
        other.isUseAstronomicalChatzosForOtherZmanim = isUseAstronomicalChatzosForOtherZmanim
    }

    override fun equals(other: Any?): Boolean = super.equals(other) && other is ZmanimCalendar &&
        isUseElevation == other.isUseElevation &&
        isUseAstronomicalChatzos == other.isUseAstronomicalChatzos &&
        isUseAstronomicalChatzosForOtherZmanim == other.isUseAstronomicalChatzosForOtherZmanim &&
        candleLightingOffset == other.candleLightingOffset

    override fun hashCode(): Int {
        var result = super.hashCode()
        result = 31 * result + isUseElevation.hashCode()
        result = 31 * result + isUseAstronomicalChatzos.hashCode()
        result = 31 * result + isUseAstronomicalChatzosForOtherZmanim.hashCode()
        return 31 * result + candleLightingOffset.hashCode()
    }

    companion object {
        /**
         * The zenith of 16.1 below geometric zenith (90). This calculation is used for determining *alos*
         * (dawn) and *tzais* (nightfall) in some opinions. It is based on the calculation that the time between dawn
         * and sunrise (and sunset to nightfall) is 72 minutes, the time that is takes to walk 4 *mil* at 18 minutes
         * a mil (*[Rambam](https://en.wikipedia.org/wiki/Maimonides)* and others). The sun's position at
         * 72 minutes before [sunrise] in Jerusalem [around the equinox / equilux](https://kosherjava.com/2022/01/12/equinox-vs-equilux-zmanim-calculations/) is
         * 16.1 below [geometric zenith][AstronomicalCalendar.GEOMETRIC_ZENITH].
         *
         * @see alos16Point1Degrees
         * @see ComprehensiveZmanimCalendar.alos16Point1Degrees
         * @see ComprehensiveZmanimCalendar.tzais16Point1Degrees
         * @see ComprehensiveZmanimCalendar.sofZmanShmaMGA16Point1Degrees
         * @see ComprehensiveZmanimCalendar.sofZmanTfilaMGA16Point1Degrees
         * @see ComprehensiveZmanimCalendar.minchaGedola16Point1Degrees
         * @see ComprehensiveZmanimCalendar.minchaKetana16Point1Degrees
         * @see ComprehensiveZmanimCalendar.plagHamincha16Point1Degrees
         * @see ComprehensiveZmanimCalendar.plagAlos16Point1DegreesToTzaisGeonim7Point083Degrees
         * @see ComprehensiveZmanimCalendar.sofZmanShmaAlos16Point1ToSunset
         */
        const val ZENITH_16_POINT_1: Double = GEOMETRIC_ZENITH + 16.1

        /**
         * The zenith of 8.5 below geometric zenith (90). This calculation is used for calculating *alos*
         * (dawn) and *tzais* (nightfall) in some opinions. This calculation is based on the position of the sun 36
         * minutes after [sunset][sunset] in Jerusalem [around the equinox / equilux](https://kosherjava.com/2022/01/12/equinox-vs-equilux-zmanim-calculations/), which
         * is 8.5 below [geometric zenith][AstronomicalCalendar.GEOMETRIC_ZENITH]. The *[Ohr Meir](https://www.worldcat.org/oclc/29283612)* considers this the time that 3 small stars are visible,
         * which is later than the required 3 medium stars.
         *
         * @see tzaisGeonim8Point5Degrees
         * @see ComprehensiveZmanimCalendar.tzaisGeonim8Point5Degrees
         */
        const val ZENITH_8_POINT_5: Double = GEOMETRIC_ZENITH + 8.5
    }
}
/** A duration multiplied by a number of hours, truncated to a nanosecond as in KosherJava, where Kotlin rounds. */
internal fun Duration.timesHours(hours: Double): Duration =
    truncate(inWholeNanoseconds.toDouble() * hours).toLong().nanoseconds

/** A number of minutes, truncated to a nanosecond as in KosherJava, where Kotlin rounds. */
internal fun minutesOf(minutes: Double): Duration =
    truncate(minutes * AstronomicalCalendar.NANOS_PER_MINUTE).toLong().nanoseconds
