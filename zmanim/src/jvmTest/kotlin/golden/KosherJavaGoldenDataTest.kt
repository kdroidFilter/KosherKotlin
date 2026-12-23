package io.github.kdroidfilter.kosherkotlin.golden

import com.kosherjava.zmanim.hebrewcalendar.Daf
import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter
import com.kosherjava.zmanim.hebrewcalendar.JewishCalendar
import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import com.kosherjava.zmanim.hebrewcalendar.TefilaRules
import com.kosherjava.zmanim.util.GeoLocation
import com.kosherjava.zmanim.util.NOAACalculator
import com.kosherjava.zmanim.util.SPACalculator
import com.kosherjava.zmanim.util.SunTimesCalculator
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.util.Locale
import kotlin.test.Test
import kotlin.test.assertEquals
import com.kosherjava.zmanim.ComprehensiveZmanimCalendar as KosherJavaCalendar

/**
 * Runs KosherJava, and checks that `GoldenData.kt`, which the tests of every target are compared with, has its results.
 *
 * After an update of KosherJava, or of the cases, `UPDATE_GOLDEN_DATA=true ./gradlew :zmanim:jvmTest` writes the file again.
 */
class KosherJavaGoldenDataTest {
    @Test
    fun goldenDataIsThatOfKosherJava() {
        val zmanim = zmanim()
        val calendar = calendar()
        val dates = dateArithmetic()
        val numbers = hebrewNumbers()
        if (System.getenv("UPDATE_GOLDEN_DATA") == "true") {
            fun list(name: String, rows: List<String>) =
                "    val $name: List<String> = listOf(\n" + rows.joinToString("") { "        \"$it\",\n" } + "    )\n"
            File("src/commonTest/kotlin/io/github/kdroidfilter/kosherkotlin/golden/GoldenData.kt").writeText(
                "package io.github.kdroidfilter.kosherkotlin.golden\n\n" +
                    "/** The results of KosherJava. Written by `KosherJavaGoldenDataTest`: do not edit. */\n" +
                    "internal object GoldenData {\n" +
                    "    /** By case of [ZMANIM_CASES], each of [ZMANIM], in µs from midnight UTC, in base 36. */\n" + list("ZMANIM", zmanim) +
                    "\n    /** By year of [CALENDAR_YEARS], the checksum of each function. */\n" + list("CALENDAR", calendar) +
                    "\n" + list("DATE_ARITHMETIC", dates) + "\n" + list("HEBREW_NUMBERS", numbers) + "}\n"
            )
            return
        }
        assertEquals(GoldenData.ZMANIM, zmanim)
        assertEquals(GoldenData.CALENDAR, calendar)
        assertEquals(GoldenData.DATE_ARITHMETIC, dates)
        assertEquals(GoldenData.HEBREW_NUMBERS, numbers)
    }

    private fun zmanim(): List<String> = ZMANIM_CASES.map { case ->
        val place = case.place
        val calendar = KosherJavaCalendar(
            GeoLocation(place.name, place.latitude, place.longitude, place.elevation, ZoneId.of(place.timeZone))
        )
        calendar.isUseElevation = case.isElevationUsed
        calendar.astronomicalCalculator = when (case.calculator) {
            "NOAA" -> NOAACalculator()
            "SPA" -> SPACalculator()
            else -> SunTimesCalculator()
        }.apply { isUseApparentSolarRadius = case.isApparentSolarRadiusUsed }
        val date = LocalDate.of(case.year, case.month, case.day)
        calendar.localDate = date
        val midnight = date.atStartOfDay(ZoneOffset.UTC).toInstant()
        ZMANIM.joinToString(" ") { (name, _) ->
            val nanos = when (val zman = KosherJavaCalendar::class.java.getMethod(name).invoke(calendar)) {
                is Instant -> Duration.between(midnight, zman).toNanos()
                is Duration -> zman.toNanos()
                else -> null
            }
            nanos?.div(1000)?.toString(36) ?: "-"
        }
    }

    private fun calendar(): List<String> {
        val locale = Locale.getDefault()
        Locale.setDefault(Locale.ENGLISH) // KosherJava translates the days of the week
        try {
            val formatter = HebrewDateFormatter()
            val rules = TefilaRules()
            val formats = listOf<(JewishCalendar) -> Any?>(
                { formatter.format(it) },
                { formatter.formatDayOfWeek(it) },
                { formatter.formatOmer(it) },
                { formatter.formatParshah(it) },
                { formatter.formatRoshChodesh(it) },
                { formatter.formatSpecialParshah(it) },
                { formatter.formatTekufaName(it) },
                { formatter.formatYomTov(it) },
                { it.getTekufaAsInstant(it.inIsrael) },
            )
            val functions = CALENDAR.map { (name, _) ->
                val method = JewishCalendar::class.java.getMethod(name)
                return@map { calendar: JewishCalendar -> method.invoke(calendar) }
            } + TEFILA.map { (name, _) ->
                val method = TefilaRules::class.java.getMethod(name, JewishCalendar::class.java)
                return@map { calendar: JewishCalendar -> method.invoke(rules, calendar) }
            } + formats
            return CALENDAR_YEARS.map { year ->
                val checksums = Array(functions.size) { Checksum() }
                var date = LocalDate.of(year, 1, 1)
                while (date.year == year) {
                    val day = date.dayOfMonth
                    val calendar = JewishCalendar(date)
                    calendar.inIsrael = day % 2 == 0
                    calendar.isMukafChoma = day % 3 == 0
                    calendar.isUseModernHolidays = day % 5 != 0
                    formatter.isHebrewFormat = day % 7 < 4
                    functions.forEachIndexed { index, function ->
                        val value = try {
                            function(calendar)
                        } catch (e: InvocationTargetException) {
                            if (e.cause is IllegalArgumentException) "invalid" else throw e
                        }
                        checksums[index].addResult(value)
                    }
                    date = date.plusDays(1)
                }
                checksums.joinToString(" ") { it.value.toString(36) }
            }
        } finally {
            Locale.setDefault(locale)
        }
    }

    private fun Checksum.addResult(value: Any?): Unit = when (value) {
        null -> add(-1)
        is Boolean -> add(if (value) 1 else 0)
        is String -> add(value)
        is Enum<*> -> add(value.name)
        is Daf -> { add(value.masechtaNumber); add(value.daf) }
        is Instant -> { add(value.epochSecond.toString()); add(value.nano) }
        is JewishDate -> { add(value.absDate); add(value.moladHours); add(value.moladMinutes); add(value.moladChalakim) }
        is Number -> add(value.toString())
        else -> error("Unexpected $value")
    }

    private fun dateArithmetic(): List<String> = DATE_OPERATIONS.mapIndexed { index, operation ->
        val random = Lcg(index)
        val checksum = Checksum()
        repeat(5000) {
            val year = 3800 + random.next(4000)
            val month = 1 + random.next(13)
            val day = 1 + random.next(31)
            val amount = 1 + random.next(if (it % 2 == 0) 40 else 3)
            val date = JewishDate()
            val isValid = try {
                date.setJewishDate(year, month, day)
                when (operation) {
                    "plusDays" -> date.plusDays(amount)
                    "minusDays" -> date.minusDays(amount)
                    "plusMonths" -> date.plusMonths(amount)
                    "minusMonths" -> date.minusMonths(amount)
                    "plusYears" -> date.plusYears(amount, false)
                    "plusYearsAdarAleph" -> date.plusYears(amount, true)
                    "minusYears" -> date.minusYears(amount, false)
                    "minusYearsAdarAleph" -> date.minusYears(amount, true)
                    "setJewishMonth" -> date.jewishMonth = 1 + amount % 13
                    else -> date.jewishYear = year + amount
                }
                true
            } catch (_: IllegalArgumentException) {
                false
            }
            if (isValid) {
                checksum.add(date.absDate)
                checksum.add(date.jewishYear * 1000 + date.jewishMonth * 40 + date.jewishDayOfMonth)
                checksum.add(date.localDate.toString())
            } else checksum.add(-1)
        }
        "$operation ${checksum.value.toString(36)}"
    }

    private fun hebrewNumbers(): List<String> = List(8) { options ->
        val formatter = HebrewDateFormatter()
        formatter.isUseGershGershayim = options and 1 != 0
        formatter.isUseFinalFormLetters = options and 2 != 0
        formatter.isUseLongHebrewYears = options and 4 != 0
        val checksum = Checksum()
        for (number in 0..9999) checksum.add(formatter.formatHebrewNumber(number))
        for (year in 3800..6000) checksum.add(formatter.getFormattedKviah(year))
        checksum.value.toString(36)
    }
}
