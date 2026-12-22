package io.github.kdroidfilter.kosherkotlin.hebrewcalendar

import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishDate.Companion.daysInJewishYear
import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishDate.Companion.isJewishLeapYear
import kotlinx.datetime.*

/**
 * A class representing a Hebrew local date. Hebrew analog to [kotlinx.datetime.LocalDate]
 * Although the Hebrew year actually starts in [HebrewMonth.TISHREI], the choice was made to assign [HebrewMonth.NISSAN]
 * with a value of 1. This may be because the year is colloquially said to start in Nissan (in accordance with the
 * opinion Maseches Rosh Hashana (TODO include source) that the world was created in Nissan).
 * **Note:** this class considers the Gregorian calendar to start at year 0, in accordance with ISO-8601.
 * @param year the Hebrew year Ano Mundi, e.g. 5783 (2023 Gregorian)
 * @param dayOfMonth the day of the month. This is a value between 1 and 30. Leap years can change the upper-bound of this number.
 * @param month the Hebrew month. This is a value between 1 and 13. The value of 13 represents Adar II on a leap year.
 * */
data class HebrewLocalDate(
    val year: Long,
    val month: HebrewMonth,
    val dayOfMonth: Int
) : Comparable<HebrewLocalDate> {
    init {
        require(year != 0L) { "year must not be 0 - year was skipped" }
//        require(year > 0) { "year must be positive: $year" } // leaving this out to make the calendar proleptic
        require(dayOfMonth in 1..30) { "dayOfMonth must be between 1 and 30: $dayOfMonth" }
        if(month == HebrewMonth.ADAR_II) require(year.isJewishLeapYear) { "$year was not leap year - month cannot be set to $month" }
        val daysInJewishMonth = JewishDate.getDaysInJewishMonth(month, year)
        require(daysInJewishMonth >= dayOfMonth) { "Cannot set dayOfMonth to $dayOfMonth; $month only had $daysInJewishMonth in the year $year" }
    }

    constructor(year: Int, month: HebrewMonth, dayOfMonth: Int) : this(year.toLong(), month, dayOfMonth)


    //-----------------------------------------------------------------------
    /**
     * Compares this date to another date.
     *
     *
     * The comparison is primarily based on the date, from earliest to latest.
     * It is "consistent with equals", as defined by [Comparable].
     *
     * @param other  the other date to compare to
     * @return the comparator value, negative if less, positive if greater
     */

    override fun compareTo(other: HebrewLocalDate): Int {
        var cmp = year - other.year
        if (cmp == 0L) {
            cmp = (
                    HebrewMonth.getTishreiBasedValue(
                        month.value,
                        year
                    ) -
                            HebrewMonth.getTishreiBasedValue(other.month.value, other.year)
                    ).toLong()
            if (cmp == 0L) {
                cmp = (dayOfMonth - other.dayOfMonth).toLong()
            }
        }
        return cmp.toInt()
    }

    /**
     * Returns this object with the [dayOfMonth] set to the given [newDayOfMonth].
     *
     * **Note:** This method does not change the month or year (e.g. passing in a value of 32 does not increment the month).
     * */
    fun withDayOfMonth(newDayOfMonth: Int) = copy(dayOfMonth = newDayOfMonth)

    /**
     * Returns this object with the [month] set to the given [newMonth].
     *
     * **Note:** This method does not change the day or year (e.g. if the [dayOfMonth] is 30 and [newMonth] only has 29 days, [dayOfMonth] will remain 30).
     * */
    fun withMonth(newMonth: HebrewMonth) = copy(month = newMonth)

    /**
     *
     * Returns this object with the [year] set to the given [newYear].
     *
     * **Note:** This method does not change the day or month (e.g. if the [month] was the leap month [HebrewMonth.ADAR_II], and [newYear] is not a leap year, the month will remain [HebrewMonth.ADAR_II]).
     * */
    fun withYear(newYear: Long) = copy(year = newYear)
    fun withYear(newYear: Int) = copy(year = newYear.toLong())

    /**
     * @return the absolute date of the Jewish date.
     */
    fun toJewishEpochDays(): Long =
        // add elapsed days this year + Days in prior years + Days elapsed before absolute year 1
        daysSinceStartOfCalendar + JEWISH_EPOCH

    val isJewishLeapYear get() = year.isJewishLeapYear

    /**
     * Returns a copy of this [HebrewLocalDate] with the specified number of days added.
     *
     *
     * This method adds the specified amount to the days field incrementing the
     * month and year fields as necessary to ensure the result remains valid.
     * The result is only invalid if the maximum/minimum year is exceeded.
     *
     *
     * For example, 2008-12-31 plus one day would result in 2009-01-01.
     *
     *
     * This instance is immutable and unaffected by this method call.
     *
     * @param days  the days to add, may be negative
     * @return a [HebrewLocalDate] based on this date with the days added, not null
     * @throws DateTimeException if the result exceeds the supported date range //TODO
     */
    fun plusDays(days: Long): HebrewLocalDate =
        if (days == 0L) this else ofElapsedDays((daysSinceStartOfCalendar + days).toInt())

    /** The days elapsed since the Sunday before Tishrei 1, 1, as [JewishDate.getJewishCalendarElapsedDays] counts them. */
    private val daysSinceStartOfCalendar: Long
        get() = JewishDate.getJewishCalendarElapsedDays(year) + JewishDate.getDaysSinceStartOfJewishYear(year, month, dayOfMonth)

    /**
     * Computes the Gregorian [LocalDate] of a given [HebrewLocalDate].
     * **Note:** this class considers the Gregorian calendar to start at year 0, in accordance with ISO-8601.
     */
    fun toLocalDateGregorian(): LocalDate {
        require(this >= STARTING_DATE_HEBREW) { "Target date ($this) must be after $STARTING_DATE_HEBREW ($STARTING_DATE_GREGORIAN). This requirement will hopefully be removed in a future release." }
        return LocalDate.fromEpochDays(toJewishEpochDays() - UNIX_EPOCH)
    }

    companion object {

        fun LocalDate.withYear(year: Int): LocalDate = LocalDate(year, month, day)
        fun LocalDate.withMonth(month: Month): LocalDate = LocalDate(year, month, day)
        fun LocalDate.withDayOfMonth(dayOfMonth: Int): LocalDate = LocalDate(year, month, day = dayOfMonth)

        /**
         * Computes the [HebrewLocalDate] of a given Gregorian date.
         * @param this the gregorian date to convert to a [HebrewLocalDate]
         */
        fun LocalDate.toHebrewDate(): HebrewLocalDate {
            require(this >= STARTING_DATE_GREGORIAN) { "Target date ($this) must be after $STARTING_DATE_GREGORIAN ($STARTING_DATE_HEBREW). This requirement will hopefully be removed in a future release." }
            return ofElapsedDays((toEpochDays() + UNIX_EPOCH - JEWISH_EPOCH).toInt())
        }

        /**
         * The Hebrew date whose [daysSinceStartOfCalendar] is [day]. The year comes from the days elapsed before
         * its Rosh Hashana (its molad and the dechiyos), not from a walk over the years: the conversion takes the same
         * few steps whatever the date.
         */
        private fun ofElapsedDays(day: Int): HebrewLocalDate {
            require(day > JewishDate.getJewishCalendarElapsedDays(1)) { "Dates before the inception of the Hebrew calendar are not supported" }
            // A year is 365.2468 days on average: the estimate is the year or the one before
            var year = (day / AVERAGE_YEAR).toInt().coerceAtLeast(1)
            while (JewishDate.getJewishCalendarElapsedDays(year + 1) < day) year++
            var dayOfMonth = day - JewishDate.getJewishCalendarElapsedDays(year)
            var month = HebrewMonth.TISHREI
            while (true) {
                val daysInMonth = JewishDate.getDaysInJewishMonth(month, year)
                if (dayOfMonth <= daysInMonth) return HebrewLocalDate(year, month, dayOfMonth)
                dayOfMonth -= daysInMonth
                month = checkNotNull(month.getNextMonthInYear(year.toLong())) { "Day $day is after the end of the year $year" }
            }
        }

        fun getNumDaysInHebrewYear(year: Long): Int = year.daysInJewishYear
        fun getNumDaysInHebrewMonth(month: HebrewMonth, year: Long): Int = JewishDate.getDaysInJewishMonth(month, year)

        /**
         * the Jewish epoch using the RD (Rata Die/Fixed Date or Reingold Dershowitz) day used in Calendrical Calculations.
         * Day 1 is January 1, 0001 Gregorian
         */
        const val JEWISH_EPOCH = -1_373_429

        /** January 1, 1970, the day 0 of [LocalDate.toEpochDays], in the same Rata Die days as [JEWISH_EPOCH]. */
        private const val UNIX_EPOCH = 719_163

        private const val AVERAGE_YEAR = 365.25

        /**
         * The start of the Hebrew calendar. Used as a reference point for converting between
         * Gregorian and Hebrew dates.
         * This currently starts at Rosh Hashana of Gregorian year 1 so as not to deal with year 0 (1 B.C.E in kotlinx-datetime).
         * Certain edge cases related to year zero were not handled correctly by the library.
         * TODO reimplement to handle those cases.
         * */
        internal val STARTING_DATE_HEBREW = HebrewLocalDate(3762, HebrewMonth.TISHREI, 1)

        /**
         * @see STARTING_DATE_HEBREW; Does not account for The Gregorian Reformation.
         * */
        internal val STARTING_DATE_GREGORIAN = LocalDate(1, Month.SEPTEMBER, 6)
    }
}
