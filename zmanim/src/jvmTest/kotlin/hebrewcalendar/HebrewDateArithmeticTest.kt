package hebrewcalendar

import com.kosherjava.zmanim.hebrewcalendar.JewishDate
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewLocalDate
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewLocalDate.Companion.toHebrewDate
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewMonth
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.plus
import org.junit.Assert.assertEquals
import org.junit.Test

class HebrewDateArithmeticTest {
    @Test
    fun `every day from 1900 to 2200 is KosherJava's, and converts back`() {
        val expected = JewishDate(java.time.LocalDate.of(1900, 1, 1))
        var date = LocalDate(1900, 1, 1)
        while (date.year < 2200) {
            val hebrew = date.toHebrewDate()
            assertEquals("$date", expected.jewishYear.toLong(), hebrew.year)
            assertEquals("$date", expected.jewishMonth, hebrew.month.value)
            assertEquals("$date", expected.jewishDayOfMonth, hebrew.dayOfMonth)
            assertEquals(date, hebrew.toLocalDateGregorian())
            expected.forward(java.util.Calendar.DATE, 1)
            date = date.plus(1, DateTimeUnit.DAY)
        }
    }

    @Test
    fun `the days added are the civil calendar's, back too`() {
        val start = LocalDate(2024, 2, 9)
        for (days in -1000L..1000L) {
            assertEquals(start.plus(days, DateTimeUnit.DAY).toHebrewDate(), start.toHebrewDate().plusDays(days))
        }
    }

    @Test
    fun `thirty days after the 30th skip a month of 29 days`() {
        // Teves has 29 days
        assertEquals(HebrewLocalDate(5784, HebrewMonth.SHEVAT, 1), HebrewLocalDate(5784, HebrewMonth.KISLEV, 29).plusDays(30))
        assertEquals(HebrewLocalDate(5785, HebrewMonth.SHEVAT, 1), HebrewLocalDate(5785, HebrewMonth.KISLEV, 30).plusDays(30))
    }

    @Test
    fun `the calendar's first years`() {
        val first = HebrewLocalDate(1, HebrewMonth.TISHREI, 1)
        var date = first
        repeat(40_000) { days ->
            assertEquals(date, first.plusDays(days.toLong()))
            val last = date.dayOfMonth == HebrewLocalDate.getNumDaysInHebrewMonth(date.month, date.year)
            date =
                if (!last) {
                    date.withDayOfMonth(date.dayOfMonth + 1)
                } else {
                    val next = date.month.getNextMonthInYear(date.year)
                    if (next == null) HebrewLocalDate(date.year + 1, HebrewMonth.TISHREI, 1) else HebrewLocalDate(date.year, next, 1)
                }
        }
    }
}
