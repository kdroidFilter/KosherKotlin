package hebrewcalendar

import io.github.kdroidfilter.kosherkotlin.ComprehensiveZmanimCalendar
import io.github.kdroidfilter.kosherkotlin.Zman
import io.github.kdroidfilter.kosherkotlin.golden.CALENDAR
import io.github.kdroidfilter.kosherkotlin.golden.ZMANIM
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.Daf
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewDateFormatter
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewMonth
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishCalendar
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishDate
import io.github.kdroidfilter.kosherkotlin.util.GeoLocation
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.isoDayNumber
import kotlinx.datetime.plus
import kotlinx.datetime.toJavaLocalDate
import org.junit.Assert
import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

/** Compares the results with those of KosherJava. `KosherJavaGoldenTest` does it on the other targets. */
class RegressionTest {
    val hdf = HebrewDateFormatter()

    val mYear = 3762
    val mMonth = 1
    val mDay = 1

    @Test
    fun `zmanim around the day that Samoa skipped are those of KosherJava`() {
        var date = LocalDate(2011, 12, 26)
        while (date < LocalDate(2012, 1, 4)) {
            for (location in TestHelper.allLocations) assertZmanimAreThoseOfKosherJava(location, listOf(date))
            date = date.plus(1, DateTimeUnit.DAY)
        }
    }

    @Test
    fun `zmanim from 1900 to 2240 are those of KosherJava`() {
        val dates = generateSequence(LocalDate(1900, 1, 1)) { it.plus(53, DateTimeUnit.DAY) }.takeWhile { it.year <= 2240 }.toList()
        for (location in TestHelper.allLocations) assertZmanimAreThoseOfKosherJava(location, dates)
    }

    /** Compares every method without parameters that returns an Instant or a Duration, to the microsecond. */
    private fun assertZmanimAreThoseOfKosherJava(location: GeoLocation, dates: List<LocalDate>) {
        val expected = com.kosherjava.zmanim.ComprehensiveZmanimCalendar(with(TestHelper) { location.toJava() })
        val actual = ComprehensiveZmanimCalendar(location, dates.first())
        for (isElevationUsed in listOf(false, true)) {
            expected.isUseElevation = isElevationUsed
            actual.isUseElevation = isElevationUsed
            for (date in dates) {
                expected.localDate = date.toJavaLocalDate()
                actual.localDate = date
                for ((method, zman) in zmanim) {
                    val expectedNanos = when (val value = method.invoke(expected)) {
                        null -> null
                        is java.time.Instant -> value.epochSecond * 1_000_000_000 + value.nano
                        else -> (value as java.time.Duration).toNanos()
                    }
                    val actualNanos = nanos(zman(actual))
                    // Those that KosherJava 3.1.0 lacks near the poles, and has since
                    if (expectedNanos == null && method.name in FIXED_AFTER_3_1_0) continue
                    if (expectedNanos == null || actualNanos == null || abs(expectedNanos - actualNanos) > 1000) {
                        assertEquals("${method.name} in ${location.locationName} on $date", expectedNanos, actualNanos)
                    }
                }
            }
        }
    }

    private val zmanim = ZMANIM.map { (name, zman) ->
        com.kosherjava.zmanim.ComprehensiveZmanimCalendar::class.java.getMethod(name) to zman
    }

    private fun nanos(value: Any?): Long? = when (value) {
        null -> null
        is kotlin.time.Instant -> value.epochSeconds * 1_000_000_000 + value.nanosecondsOfSecond
        is kotlin.time.Duration -> value.inWholeNanoseconds
        is Zman.DateBased -> nanos(value.momentOfOccurrence)
        is Zman.ValueBased -> nanos(value.duration)
        else -> error("Unexpected $value")
    }

    @Test
    fun assertConstructorWorks() {
        val year = mYear + 1
        val month = mMonth + 1
        val day = mDay + 1
        val jd = JewishDate(year, io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewMonth.getMonthForValue(month), day)
        assertEquals(year, jd.hebrewLocalDate.year.toInt())
        assertEquals(month, jd.hebrewLocalDate.month.value)
        assertEquals(day, jd.jewishDayOfMonth)
    }

    @Test
    fun assertSetYearWorks() {
        val year = mYear + 1
        val jd = JewishDate(mYear, io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewMonth.getMonthForValue(mMonth), mDay)
        jd.jewishYear = year.toLong()
        assertEquals(year, jd.hebrewLocalDate.year.toInt())
        assertEquals(mMonth, jd.hebrewLocalDate.month.value)
        assertEquals(mDay, jd.jewishDayOfMonth)
    }

    @Test
    fun assertSetMonthWorks() {
        val month = mMonth + 1
        val jd = JewishDate(mYear, io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewMonth.getMonthForValue(mMonth), mDay)
        jd.setJewishMonth(io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewMonth.getMonthForValue(month))
        assertEquals(mYear, jd.hebrewLocalDate.year.toInt())
        assertEquals(month, jd.hebrewLocalDate.month.value)
        assertEquals(mDay, jd.jewishDayOfMonth)
    }

    @Test
    fun `every zman of KosherJava is compared`() {
        val names = com.kosherjava.zmanim.ComprehensiveZmanimCalendar::class.java.methods
            .filter { it.parameterCount == 0 && (it.returnType == java.time.Instant::class.java || it.returnType == java.time.Duration::class.java) }
            .map { it.name }
        assertEquals(names.toSortedSet(), ZMANIM.map { it.first }.toSortedSet())
    }

    @Test
    fun `calendar from the year 2 to 2240 is that of KosherJava`() {
        val calendar = CALENDAR.map { (name, function) -> com.kosherjava.zmanim.hebrewcalendar.JewishCalendar::class.java.getMethod(name) to function }
        for (variant in 0..<4) {
            var date = LocalDate(2, 1, 1 + variant)
            while (date.year < 2240) {
                val expected = com.kosherjava.zmanim.hebrewcalendar.JewishCalendar(date.toJavaLocalDate())
                expected.inIsrael = variant % 2 == 0
                expected.isMukafChoma = variant >= 2
                expected.isUseModernHolidays = variant < 3
                val actual = JewishCalendar(date)
                actual.inIsrael = expected.inIsrael
                actual.isMukafChoma = expected.isMukafChoma
                actual.isUseModernHolidays = expected.isUseModernHolidays
                for ((method, function) in calendar) {
                    val expectedValue = try {
                        text(method.invoke(expected))
                    } catch (e: java.lang.reflect.InvocationTargetException) {
                        if (e.cause is IllegalArgumentException) "invalid" else throw e
                    }
                    val actualValue =
                        if (actual.isPurimMeshulash && method.name in WITHOUT_PURIM_MESHULASH_IN_3_1_0) continue
                        else try { text(function(actual)) } catch (_: IllegalArgumentException) { "invalid" }
                    if (expectedValue != actualValue) assertEquals("${method.name} on $date", expectedValue, actualValue)
                }
                date = date.plus(if (date.year in 1950..2050) 1 else 13, DateTimeUnit.DAY)
            }
        }
    }

    private fun text(value: Any?): String = when (value) {
        is HebrewMonth -> value.value.toString()
        is DayOfWeek -> (value.isoDayNumber % 7 + 1).toString()
        is Daf -> "${value.masechtaNumber} ${value.daf}"
        is com.kosherjava.zmanim.hebrewcalendar.Daf -> "${value.masechtaNumber} ${value.daf}"
        is JewishDate -> "${value.absDate} ${value.moladHours} ${value.moladMinutes} ${value.moladChalakim}"
        is com.kosherjava.zmanim.hebrewcalendar.JewishDate -> "${value.absDate} ${value.moladHours} ${value.moladMinutes} ${value.moladChalakim}"
        else -> value.toString()
    }

    private companion object {
        /** *Purim Meshulash* was only added to KosherJava after 3.1.0. */
        val WITHOUT_PURIM_MESHULASH_IN_3_1_0 = setOf("getYomTovIndex", "isYomTov")

        val FIXED_AFTER_3_1_0 = setOf(
            "getBainHashmashosYereim13Point5Minutes",
            "getBainHashmashosYereim16Point875Minutes",
            "getBainHashmashosYereim18Minutes",
            "getCandleLighting",
        )
    }

    /*fun testAllTimes() {
        val delimiter = "\t"
        val location = GeoLocation(
            "Lakewood, NJ",
            40.096,
            -74.222,
            29.02,
            TimeZone.of("America/New_York")
        )
        val calc = ComplexZmanimCalendar(location)
        val javaCalc = com.kosherjava.zmanim.java.zmanim.ComplexZmanimCalendar(
            com.kosherjava.zmanim.java.zmanim.util.GeoLocation(
                location.locationName,
                location.latitude,
                location.longitude,
                java.util.TimeZone.getTimeZone(location.timeZone.toJavaZoneId())
            )
        )

//        calc.isUseElevation = true
        println("Time zone of calc.calendar: ${calc.geoLocation.timeZone}")
        val lines = Files.readAllLines(File("./zmanim_Lakewood_NJ.tsv").toPath()).drop(1)
        var zoneOffset: UtcOffset? = null
        val pattern = DateTimeFormatter.ofPattern("MMM d, uuuu")

        for (line in lines) {
            val fields = line.split(delimiter)
            try {
                val quote = "\""
                val civilDate = java.time.LocalDate.parse(fields.first().removeSurrounding(quote), pattern).toKotlinLocalDate()
                val tz = calc.geoLocation.timeZone
                println("Zone id: $tz")
                val atStartOfDay = civilDate.atStartOfDayIn(tz)
                println("At start of day: $atStartOfDay")
                val offsetInSeconds = tz.rawOffset.milliseconds.inWholeSeconds.toInt()
                if (zoneOffset == null) {
                    val (hr, min, sec) = offsetInSeconds.toHrMinSec()
                    zoneOffset = UtcOffset(hr,min, sec)
                }
                calc.localDate = atStartOfDay.toLocalDateTime(tz)
                val jewishDate = JewishDate(calc.localDate.date)
                val jewishCalendar = JewishCalendar(calc.localDate.date)
                Assert.assertEquals(fields[1].removeSurrounding(quote), jewishDate.toString())
//                assertYomTovOrParshaMatches(jewishDate, jewishCalendar, fields, quote)
                val timeFormatter = DateTimeFormatter.ofPattern("h:mm:ss a")
                fun Instant?.fmt() =
                    this?.let { java.time.Instant.ofEpochSecond(it.epochSeconds)?.atOffset(ZoneOffset.ofTotalSeconds(offsetInSeconds))?.also { println(it) }?.format(timeFormatter) }
                var col = 4
                Assert.assertEquals(fields[col++], jewishCalendar.dafYomiBavli?.let { "${it.masechtaTransliterated} ${it.daf}" })
                Assert.assertEquals(fields[col++], calc.alos120.fmt())
                Assert.assertEquals(fields[col++], calc.alos120Zmanis.fmt())
                Assert.assertEquals(fields[col++], calc.alos26Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.alos96.fmt())
                Assert.assertEquals(fields[col++], calc.alos96Zmanis.fmt())
                Assert.assertEquals(fields[col++], calc.alos19Point8Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.alos19Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.alos90.fmt())
                Assert.assertEquals(fields[col++], calc.alos90Zmanis.fmt())
                Assert.assertEquals(fields[col++], calc.alos18Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.alosBaalHatanya.fmt())
                Assert.assertEquals(fields[col++], calc.alos16Point1Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.alos72.fmt())
                Assert.assertEquals(fields[col++], calc.alos72Zmanis.fmt())
//                Assert.assertEquals(fields[col++], calc.alos60.fmt())
                Assert.assertEquals(fields[col++], calc.misheyakir11Point5Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.misheyakir11Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.misheyakir10Point2Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.misheyakir9Point5Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.misheyakir7Point65Degrees.fmt())
//                Assert.assertEquals(fields[col++], calc.sunrise.fmt())
                Assert.assertEquals(fields[col++], calc.seaLevelSunrise.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA120Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA16Point1Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA18Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA19Point8Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA72Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA72MinutesZmanis.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA90Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA90MinutesZmanis.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA96Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA96MinutesZmanis.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaAlos16Point1ToSunset.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaAlos16Point1ToTzaisGeonim7Point083Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA16Point1DegreesToFixedLocalChatzos.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA18DegreesToFixedLocalChatzos.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA90MinutesToFixedLocalChatzos.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaMGA72MinutesToFixedLocalChatzos.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaGRASunriseToFixedLocalChatzos.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShma3HoursBeforeChatzos.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaAteretTorah.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaBaalHatanya.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanShmaGRA.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaMGA120Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaMGA16Point1Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaMGA18Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaMGA19Point8Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaMGA72Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaMGA72MinutesZmanis.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaMGA90Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaMGA90MinutesZmanis.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaMGA96Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaMGA96MinutesZmanis.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaGRASunriseToFixedLocalChatzos.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfila2HoursBeforeChatzos.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilahAteretTorah.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaBaalHatanya.fmt())
                Assert.assertEquals(fields[col++], calc.sofZmanTfilaGRA.fmt())
                Assert.assertEquals(fields[col++], calc.chatzos.fmt())
                Assert.assertEquals(fields[col++], calc.fixedLocalChatzos.fmt())

                Assert.assertEquals(fields[col++], calc.minchaGedola.fmt()) // Mincha Gedola GRA in spreadsheet
                Assert.assertEquals(fields[col++], calc.minchaGedolaBaalHatanya.fmt())
                Assert.assertEquals(fields[col++], calc.minchaGedola72Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.minchaGedola16Point1Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.minchaGedolaAteretTorah.fmt())
                Assert.assertEquals(fields[col++], calc.minchaGedolaGreaterThan30.fmt())
                Assert.assertEquals(fields[col++], calc.minchaGedolaBaalHatanyaGreaterThan30.fmt())
                Assert.assertEquals(fields[col++], calc.minchaGedolaGRAFixedLocalChatzos30Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.minchaGedolaAhavatShalom.fmt())

                Assert.assertEquals(fields[col++], calc.samuchLeMinchaKetanaGRA.fmt())

                Assert.assertEquals(fields[col++], calc.minchaKetana.fmt()) //gra?
                Assert.assertEquals(fields[col++], calc.minchaKetanaBaalHatanya.fmt())
                Assert.assertEquals(fields[col++], calc.samuchLeMinchaKetana16Point1Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.minchaKetana16Point1Degrees.fmt())
                Assert.assertEquals(fields[col++], calc.samuchLeMinchaKetana72Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.minchaKetana72Minutes.fmt())
                Assert.assertEquals(fields[col++], calc.minchaKetanaAteretTorah.fmt())
                Assert.assertEquals(fields[col++], calc.minchaKetanaGRAFixedLocalChatzosToSunset.fmt())
                Assert.assertEquals(fields[col++], calc.minchaKetanaAhavatShalom.fmt())

                Assert.assertEquals(fields[col++], calc.plagHamincha.fmt())
// Plag Hamincha
// Plag Hamincha Baal Hatanya
//Plag Hamincha 60 Minutes
//Plag Hamincha 72 Minutes
//Plag Hamincha 72 Minutes Zmaniyos
//Plag Hamincha 16.1°
//Plag Hamincha 18°
//Plag Hamincha 19.8°
//Plag Hamincha 90 Minutes
//Plag Hamincha 90 Minutes Zmaniyos
//Plag Hamincha 96 Minutes
//Plag Hamincha 96 Minutes Zmaniyos
//Plag Hamincha 120 Minutes
//Plag Hamincha 120 Minutes Zmaniyos
//Plag Hamincha Alos 16.1° To Sunset
// Plag Hamincha Ahavat Shalom
//Plag Hamincha Alos 16.1° To Tzais Geonim 7.083°
//Plag Hamincha 26°
// Plag Hamincha Ateret Torah
// Plag Hamincha Fixed Local Chatzos to Sunset
//Bain Hasmashos Yereim 3.05
//Bain Hasmashos Yereim 2.8
//Bain Hasmashos Yereim 18 Minutes
//Bain Hasmashos Yereim 16.875 Minutes
//Bain Hasmashos Yereim 2.1°
//Bain Hasmashos Yereim 13.5 Minutes
//Candle Lighting 18 Minutes
// Sunset (Sea Level)
//Sunset (25.58 Meters)
//Bain Hasmashos Rabainu Tam 13.5 Minutes Before 7.083°
//Bain Hasmashos Rabainu Tam 58.5 Minutes
//Bain Hasmashos Rabainu Tam 13.24°
//Bain Hasmashos Rabainu Tam 2 Stars
//Tzais Geonim 3.65°
//Tzais Geonim 3.676°
//Tzais Geonim 3.7°
//Tzais Geonim 3.8°
//Tzais Geonim 4.37°
//Tzais Geonim 4.61°
//Tzais Geonim 4.8°
//Tzais Geonim 5.88°
//Tzais Geonim 5.95°
// Tzais Baal Hatanya
//Tzais Geonim 6.45°
//Tzais Geonim 7.083°
//Tzais Geonim 7.67°
//Tzais 50 Minutes
//Tzais 60 Minutes
//Tzais Geonim 8.5°
//Tzais 72 Minutes
//Tzais Geonim 9.3°
//Tzais Geonim 9.75°
//Tzais 72 Minutes Zmaniyos
//Tzais 16.1°
//Tzais 90 Minutes
//Tzais 90 Minutes Zmaniyos
//Tzais 18°
//Tzais 19.8°
//Tzais 96 Minutes
//Tzais 96 Minutes Zmaniyos
//Tzais 26°
//Tzais 120 Minutes
//Tzais 120 Minutes Zmaniyos
// Chatzos Halayla
// Molad
//Techilas Zman Kiddush Levana 3 Days
//Techilas Zman Kiddush Levana 7 Days
// Sof Zman Kiddush Levana Between Moldos
//Sof Zman Kiddush Levana 15 Days
// Shaah Zmanis GRA
// Shaah Zmanis Baal Hatanya
//Shaah Zmanis 72 Minutes
//Shaah Zmanis 72 Minutes Zmaniyos
//Shaah Zmanis 16.1°
//Shaah Zmanis 90 Minutes
//Shaah Zmanis 90 Minutes Zmaniyos
//Shaah Zmanis 18°
//Shaah Zmanis 19.8°
//Shaah Zmanis 96 Minutes
//Shaah Zmanis 96 Minutes Zmaniyos
//Shaah Zmanis 26°
//Shaah Zmanis 120 Minutes
//Shaah Zmanis 120 Minutes Zmaniyos
// Shaah Zmanit Ateret Torah
// Shaah Zmanit Ahavat Shalom
// Tachanun Shacharis
// Tachanun Mincha
// Hallel
// Hallel Shalem
            } catch (t: Throwable) {
                if (t is AssertionError) throw t
                t.printStackTrace()
                continue
            }
        }
    }*/

    private fun assertYomTovOrParshaMatches(
        jewishDate: JewishDate,
        jewishCalendar: io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishCalendar,
        fields: List<String>,
        quote: String
    ) {
        val formatted = hdf.format(jewishDate)
        println("Date format: $formatted, parsha/yom tov: ${getParshaOrYomTov(jewishCalendar)}")
        val escapedParshaOrYomTov = fields[3].removeSurrounding(quote)
        Assert.assertEquals(
            escapedParshaOrYomTov,
            getParshaOrYomTov(jewishCalendar)
        )
    }

    private fun getParshaOrYomTov(jewishCalendar: io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishCalendar) =
        hdf
            .transliteratedParshiosList[jewishCalendar.parshah]
            ?.let {
                val specialShabbos = jewishCalendar.specialShabbos
                if (specialShabbos != io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishCalendar.Parsha.NONE) "$it, ${hdf.transliteratedParshiosList[specialShabbos]}" else it
            }
            ?.ifBlank {
                jewishCalendar
                    .yomTovIndex
                    .takeIf { it >= 0 }
                    ?.let { hdf.transliteratedHolidayList[it].takeIf { it !in arrayOf("Erev Pesach"/*, "Chol Hamoed Pesach"*/) } }
                    ?: when {
                        jewishCalendar.isYomKippurKatan -> "Yom Kippur Katan"
                        jewishCalendar.isRoshChodesh -> {
                            "Rosh Chodesh ${
                                hdf.transliteratedMonthList[
                                    if (jewishCalendar.jewishDayOfMonth >= 29) jewishCalendar.hebrewLocalDate.month.value/*intentionally +1 month*/
                                    else jewishCalendar.hebrewLocalDate.month.value - 1
                                ]
                            }"
                        }

                        else -> null
                    }
            } ?: ""
}