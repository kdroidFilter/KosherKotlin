package io.github.kdroidfilter.kosherkotlin.golden

import io.github.kdroidfilter.kosherkotlin.ComprehensiveZmanimCalendar
import io.github.kdroidfilter.kosherkotlin.Zman
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.Daf
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewDateFormatter
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewMonth
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishCalendar
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishDate
import io.github.kdroidfilter.kosherkotlin.util.GeoLocation
import io.github.kdroidfilter.kosherkotlin.util.NOAACalculator
import io.github.kdroidfilter.kosherkotlin.util.SPACalculator
import io.github.kdroidfilter.kosherkotlin.util.SunTimesCalculator
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.plus
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration
import kotlin.time.Instant

/** Compares the results on every target with those of KosherJava, in [GoldenData]. */
class KosherJavaGoldenTest {
    @Test
    fun zmanimAreThoseOfKosherJava() {
        val differences = mutableListOf<String>()
        var max = 0L
        ZMANIM_CASES.forEachIndexed { index, case ->
            val expected = GoldenData.ZMANIM[index].split(' ')
            assertEquals(ZMANIM.size, expected.size)
            val date = LocalDate(case.year, case.month, case.day)
            val calendar = ComprehensiveZmanimCalendar(
                GeoLocation(case.place.name, case.place.latitude, case.place.longitude, case.place.elevation, TimeZone.of(case.place.timeZone)),
                date,
            )
            calendar.isUseElevation = case.isElevationUsed
            calendar.astronomicalCalculator = when (case.calculator) {
                "NOAA" -> NOAACalculator()
                "SPA" -> SPACalculator()
                else -> SunTimesCalculator()
            }.apply { isUseApparentSolarRadius = case.isApparentSolarRadiusUsed }
            val midnight = Instant.fromEpochSeconds(date.toEpochDays() * 86_400L)
            ZMANIM.forEachIndexed { zman, (name, function) ->
                val golden = expected[zman].takeIf { it != "-" }?.toLong(36)
                val actual = micros(function(calendar), midnight)
                val difference = if (golden == null || actual == null) null else abs(golden - actual)
                if (difference != null) max = maxOf(max, difference)
                if (golden != actual && (difference == null || difference > TOLERANCE_MICROS)) {
                    differences += "$name at ${case.place} on $date (${case.calculator}): $actual instead of $golden µs"
                }
            }
        }
        println("Zmanim: ${ZMANIM_CASES.size * ZMANIM.size} compared, up to $max µs from KosherJava")
        assertTrue(differences.isEmpty(), "${differences.size} differences\n" + differences.take(20).joinToString("\n"))
    }

    private fun micros(zman: Any?, midnight: Instant): Long? = when (zman) {
        null -> null
        is Instant -> (zman - midnight).inWholeMicroseconds
        is Duration -> zman.inWholeMicroseconds
        is Zman.DateBased -> micros(zman.momentOfOccurrence, midnight)
        is Zman.ValueBased -> micros(zman.duration, midnight)
        else -> error("Unexpected $zman")
    }

    @Test
    fun calendarIsThatOfKosherJava() {
        val formatter = HebrewDateFormatter()
        val formats: List<Pair<String, (JewishCalendar) -> Any?>> = listOf(
            "format" to { formatter.format(it) },
            "formatDayOfWeek" to { formatter.formatDayOfWeek(it) },
            "formatOmer" to { formatter.formatOmer(it) },
            "formatParshah" to { formatter.formatParshah(it) },
            "formatRoshChodesh" to { formatter.formatRoshChodesh(it) },
            "formatSpecialParshah" to { formatter.formatSpecialParshah(it) },
            "formatTekufaName" to { formatter.formatTekufaName(it) },
            "formatYomTov" to { formatter.formatYomTov(it) },
            "getTekufaAsInstant" to { it.getTekufaAsInstant(it.inIsrael) },
        )
        val functions = CALENDAR + TEFILA + formats
        val differences = mutableListOf<String>()
        CALENDAR_YEARS.forEachIndexed { index, year ->
            val checksums = Array(functions.size) { Checksum() }
            var date = LocalDate(year, 1, 1)
            while (date.year == year) {
                val day = date.day
                val calendar = JewishCalendar(date)
                calendar.inIsrael = day % 2 == 0
                calendar.isMukafChoma = day % 3 == 0
                calendar.isUseModernHolidays = day % 5 != 0
                formatter.isHebrewFormat = day % 7 < 4
                functions.forEachIndexed { function, (name, call) ->
                    val value =
                        if (calendar.isPurimMeshulash && name in WITHOUT_PURIM_MESHULASH_IN_3_1_0) WITHOUT_PURIM_MESHULASH_IN_3_1_0[name]
                        else try { call(calendar) } catch (_: IllegalArgumentException) { "invalid" }
                    checksums[function].addResult(value)
                }
                date = date.plus(1, DateTimeUnit.DAY)
            }
            val expected = GoldenData.CALENDAR[index].split(' ')
            assertEquals(functions.size, expected.size)
            functions.forEachIndexed { function, (name, _) ->
                if (checksums[function].value.toString(36) != expected[function]) differences += "$name in $year"
            }
        }
        assertTrue(differences.isEmpty(), "${differences.size} differences\n" + differences.take(40).joinToString("\n"))
    }

    private fun Checksum.addResult(value: Any?): Unit = when (value) {
        null -> add(-1)
        is Boolean -> add(if (value) 1 else 0)
        is String -> add(value)
        is HebrewMonth -> add(value.value.toString())
        is DayOfWeek -> add(((value.ordinal + 1) % 7 + 1).toString())
        is Enum<*> -> add(value.name)
        is Daf -> { add(value.masechtaNumber); add(value.daf) }
        is Instant -> { add(value.epochSeconds.toString()); add(value.nanosecondsOfSecond) }
        is JewishDate -> { add(value.absDate); add(value.moladHours); add(value.moladMinutes); add(value.moladChalakim) }
        is Number -> add(value.toString())
        else -> error("Unexpected $value")
    }

    @Test
    fun dateArithmeticIsThatOfKosherJava() {
        val actual = DATE_OPERATIONS.mapIndexed { index, operation ->
            val random = Lcg(index)
            val checksum = Checksum()
            repeat(5000) {
                val year = 3800 + random.next(4000)
                val month = 1 + random.next(13)
                val day = 1 + random.next(31)
                val amount = 1 + random.next(if (it % 2 == 0) 40 else 3)
                val date = JewishDate()
                val isValid = try {
                    date.setJewishDate(year.toLong(), HebrewMonth.getMonthForValue(month), day)
                    when (operation) {
                        "plusDays" -> date.plusDays(amount)
                        "minusDays" -> date.minusDays(amount)
                        "plusMonths" -> date.plusMonths(amount)
                        "minusMonths" -> date.minusMonths(amount)
                        "plusYears" -> date.plusYears(amount, false)
                        "plusYearsAdarAleph" -> date.plusYears(amount, true)
                        "minusYears" -> date.minusYears(amount, false)
                        "minusYearsAdarAleph" -> date.minusYears(amount, true)
                        "setJewishMonth" -> date.jewishMonth = HebrewMonth.getMonthForValue(1 + amount % 13)
                        else -> date.jewishYear = (year + amount).toLong()
                    }
                    true
                } catch (_: IllegalArgumentException) {
                    false
                }
                if (isValid) {
                    checksum.add(date.absDate)
                    checksum.add(date.jewishYear.toInt() * 1000 + date.jewishMonth.value * 40 + date.jewishDayOfMonth)
                    checksum.add(date.gregorianLocalDate.toString())
                } else checksum.add(-1)
            }
            "$operation ${checksum.value.toString(36)}"
        }
        assertEquals(GoldenData.DATE_ARITHMETIC, actual)
    }

    @Test
    fun hebrewNumbersAreThoseOfKosherJava() {
        val formatter = HebrewDateFormatter()
        val actual = List(8) { options ->
            formatter.isUseGershGershayim = options and 1 != 0
            formatter.isUseFinalFormLetters = options and 2 != 0
            formatter.isUseLongHebrewYears = options and 4 != 0
            val checksum = Checksum()
            for (number in 0..9999) checksum.add(formatter.formatHebrewNumber(number))
            for (year in 3800..6000) checksum.add(formatter.getFormattedKviah(year))
            checksum.value.toString(36)
        }
        assertEquals(GoldenData.HEBREW_NUMBERS, actual)
    }

    private companion object {
        /** The trigonometric functions of the targets differ in their last digits, which is far less than a millisecond. */
        const val TOLERANCE_MICROS = 10L

        /** *Purim Meshulash* was only added to KosherJava after 3.1.0, that the data are from. */
        val WITHOUT_PURIM_MESHULASH_IN_3_1_0 = mapOf("getYomTovIndex" to -1, "isYomTov" to false, "formatYomTov" to "")
    }
}
