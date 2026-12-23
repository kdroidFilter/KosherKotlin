/*
 * Zmanim Java API
 * Copyright (C) 2017 - 2023 Eliyahu Hershfeld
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
 * or connect to: http://www.gnu.org/licenses/old-licenses/lgpl-2.1.html
 */
package io.github.kdroidfilter.kosherkotlin.hebrewcalendar

import kotlinx.datetime.TimeZone

/**
 * This class calculates the [Talmud Yerusalmi](https://en.wikipedia.org/wiki/Jerusalem_Talmud) [Daf Yomi](https://en.wikipedia.org/wiki/Daf_Yomi) page ([Daf]) for the a given date.
 *
 * @author  elihaidv
 * @author  Eliyahu Hershfeld 2017 - 2023
 */
object YerushalmiYomiCalculator {
    @Deprecated("The daf only depends on the date: this has no effect")
    var timeZone: TimeZone = TimeZone.currentSystemDefault()

    /** The start of the first Daf Yomi Yerushalmi cycle, February 2, 1980 / 15 Shevat, 5740, as an [absolute date][JewishDate.absDate]. */
    private const val START_DAY = 722_847

    /** The number of pages in the Talmud Yerushalmi. */
    private const val WHOLE_SHAS_DAFS: Int = 1554

    /** The number of pages per *masechta* (tractate). */
    private val BLATT_PER_MASECHTA: IntArray = intArrayOf(
        68, 37, 34, 44, 31, 59, 26, 33, 28, 20, 13, 92, 65, 71, 22, 22, 42, 26, 26, 33, 34, 22,
        19, 85, 72, 47, 40, 47, 54, 48, 44, 37, 34, 44, 9, 57, 37, 19, 13
    )

    /**
     * Returns the [Daf Yomi](https://en.wikipedia.org/wiki/Daf_Yomi)
     * [Yerusalmi](https://en.wikipedia.org/wiki/Jerusalem_Talmud) page ([Daf]) for a given date.
     * The first Daf Yomi cycle started on 15 Shevat (Tu Bishvat), 5740 (February, 2, 1980) and calculations
     * prior to this date will result in an IllegalArgumentException thrown. A null will be returned on Tisha B'Av or
     * Yom Kippur.
     *
     * @param calendar
     * the calendar date for calculation
     * @return the [Daf] or null if the date is on Tisha B'Av or Yom Kippur.
     *
     * @throws IllegalArgumentException
     * if the date is prior to the February 2, 1980, the start of the first Daf Yomi Yerushalmi cycle
     */
    fun getDafYomiYerushalmi(calendar: JewishCalendar): Daf? {
        // There isn't Daf Yomi on Yom Kippur or Tisha B'Av.
        val yomTovIndex = calendar.yomTovIndex
        if (yomTovIndex == JewishCalendar.YOM_KIPPUR || yomTovIndex == JewishCalendar.TISHA_BEAV) return null

        val day = calendar.absDate
        require(day >= START_DAY) {
            "${calendar.gregorianLocalDate} is prior to organized Daf Yomi Yerushalmi cycles that started on 1980-02-02"
        }
        val cycleStart = cycleOf(day).start
        var dafNo = day - cycleStart - getNumOfSpecialDays(cycleStart, day)
        for (masechta in BLATT_PER_MASECHTA.indices) {
            if (dafNo < BLATT_PER_MASECHTA[masechta]) return Daf(masechta, dafNo + 1)
            dafNo -= BLATT_PER_MASECHTA[masechta]
        }
        return null
    }

    private class Cycle(val start: Int, val end: Int)

    // The cycles can only be counted one by one: the last one used is most often that of the next date
    private var lastCycle = Cycle(START_DAY, getCycleEnd(START_DAY))

    private fun cycleOf(day: Int): Cycle {
        var cycle = lastCycle
        if (day in cycle.start..cycle.end) return cycle
        if (day < cycle.start) cycle = Cycle(START_DAY, getCycleEnd(START_DAY))
        while (day > cycle.end) cycle = Cycle(cycle.end + 1, getCycleEnd(cycle.end + 1))
        lastCycle = cycle
        return cycle
    }

    /** The last day of the cycle that starts on [start], which the days without a *daf* postpone. */
    private fun getCycleEnd(start: Int): Int {
        var end = start + WHOLE_SHAS_DAFS - 1
        var specialDays = getNumOfSpecialDays(start, end)
        while (specialDays > 0) {
            val newStart = end + 1
            end += specialDays
            specialDays = getNumOfSpecialDays(newStart, end)
        }
        return end
    }

    /** The number of days without a *daf*, *Yom Kippur* and *Tisha B'Av*, from [start] to [end], both included. */
    private fun getNumOfSpecialDays(start: Int, end: Int): Int {
        var specialDays = 0
        for (year in yearOf(start)..yearOf(end)) {
            val yomKippur = absDateOf(year, HebrewMonth.TISHREI, 10)
            var tishaBeav = absDateOf(year, HebrewMonth.AV, 9)
            if (tishaBeav % 7 == 6) tishaBeav++ // on Shabbos, it is postponed
            if (yomKippur in start..end) specialDays++
            if (tishaBeav in start..end) specialDays++
        }
        return specialDays
    }

    private fun yearOf(absDate: Int): Int = hebrewDateOf(absDate - HebrewLocalDate.JEWISH_EPOCH) { year, _, _ -> year }

    private fun absDateOf(year: Int, month: HebrewMonth, dayOfMonth: Int): Int =
        hebrewElapsedDays(year, month, dayOfMonth) + HebrewLocalDate.JEWISH_EPOCH
}
