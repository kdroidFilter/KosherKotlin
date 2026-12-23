package io.github.kdroidfilter.kosherkotlin.hebrewcalendar

import io.github.kdroidfilter.kosherkotlin.hebrewcalendar.JewishDate.Companion.isJewishLeapYear

/*
 * Conversions between a Hebrew date and a number of days, by arithmetic and in Ints: JavaScript has no fast 64-bit integer.
 *
 * The days are either elapsed days, from the Sunday before Tishrei 1 of the year 1, as counted by
 * JewishDate.getJewishCalendarElapsedDays, or absolute dates (Rata Die), 1 being January 1, 1.
 */

/** January 1, 1970, the day 0 of `LocalDate.toEpochDays`, as an absolute date. */
internal const val ABS_DATE_OF_EPOCH_DAY_0 = 719_163

/** The mean Jewish year: 235 lunar months in 19 years. */
private const val MEAN_YEAR = 235 * 765_433.0 / (19 * 25_920)

/** Calls [block] with the year, the month and the day of the month that are [day] elapsed days, 2 or more. */
internal inline fun <R> hebrewDateOf(day: Int, block: (year: Int, month: HebrewMonth, dayOfMonth: Int) -> R): R {
    var year = estimateYear(day)
    var yearStart = JewishDate.getJewishCalendarElapsedDays(year)
    var nextYearStart: Int
    if (yearStart >= day) { // the estimate was a year late
        year--
        nextYearStart = yearStart
        yearStart = JewishDate.getJewishCalendarElapsedDays(year)
    } else {
        nextYearStart = JewishDate.getJewishCalendarElapsedDays(year + 1)
        while (nextYearStart < day) { // or early
            year++
            yearStart = nextYearStart
            nextYearStart = JewishDate.getJewishCalendarElapsedDays(year + 1)
        }
    }
    val yearLength = nextYearStart - yearStart
    val dayOfYear = day - yearStart - 1 // from 0
    val monthAndDay = monthAndDayOf(dayOfYear, yearLength)
    val monthOfYear = monthAndDay shr 16 // 1 for Tishrei
    return block(year, hebrewMonthOf(monthOfYear, year), (monthAndDay and 0xFFFF) / 2218 + 1)
}

internal fun estimateYear(day: Int): Int = ((day / MEAN_YEAR).toInt() + 1).coerceAtLeast(1)

/**
 * The month of the year in the high 16 bits, and the day in the low ones, in 2218ths. It is an affine approximation of the
 * lengths of the months, corrected by the only thing that they depend on, the length of the year. From KosherJava.
 */
internal fun monthAndDayOf(dayOfYear: Int, yearLength: Int): Int {
    val correction = (yearLength * (if (dayOfYear < 88) 239 else 187)) and 0xFF
    return dayOfYear * 2218 + 62048 + correction * 32
}

internal fun hebrewMonthOf(monthOfYear: Int, year: Int): HebrewMonth {
    val month = monthOfYear + 6
    val lastMonth = if (year.isJewishLeapYear) 13 else 12
    return MONTHS[(if (month <= lastMonth) month else month - lastMonth) - 1]
}

private val MONTHS = HebrewMonth.entries.toTypedArray()

/** The elapsed days on the [dayOfMonth] of [month] in [year]. */
internal fun hebrewElapsedDays(year: Int, month: HebrewMonth, dayOfMonth: Int): Int {
    val yearStart = JewishDate.getJewishCalendarElapsedDays(year)
    val yearLength = JewishDate.getJewishCalendarElapsedDays(year + 1) - yearStart
    return yearStart + hebrewDayOfYear(year, yearLength, month, dayOfMonth)
}

/** The day of the year, from 1 on Rosh Hashana, of a date in a [year] of [yearLength] days. */
internal fun hebrewDayOfYear(year: Int, yearLength: Int, month: HebrewMonth, dayOfMonth: Int): Int {
    val isLeapYear = year.isJewishLeapYear
    val monthOfYear = (month.value + (if (isLeapYear) 6 else 5)) % (if (isLeapYear) 13 else 12) + 1
    val priorMonths = (monthOfYear * 945 - 926 + (if (isLeapYear) 8 else 0)) / 32
    val kviah = yearLength - (if (isLeapYear) 384 else 354) // -1, 0 or 1: a short Kislev or a long Cheshvan
    return priorMonths + dayOfMonth + if (5 - monthOfYear * 2 < kviah) kviah else 0
}
