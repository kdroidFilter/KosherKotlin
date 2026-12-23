/*
 * Zmanim Java API
 * Copyright (C) 2011-2020 Eliyahu Hershfeld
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
 * or connect to: http://www.gnu.org/licenses/old-licenses/lgpl-2.1.html
 */
package io.github.kdroidfilter.kosherkotlin.hebrewcalendar

/**
 * This class calculates the Daf Yomi Bavli page (daf) for a given date. To calculate Daf Yomi Yerushalmi
 * use the [YerushalmiYomiCalculator]. The library may cover Mishna Yomi etc. at some point in the future.
 *
 * @author  Bob Newell (original C code)
 * @author  Eliyahu Hershfeld 2011 - 2020
 */
object YomiCalculator {
    /** The start of the first Daf Yomi Bavli cycle, September 11, 1923 / Rosh Hashana 5684, as an [absolute date][JewishDate.absDate]. */
    private const val START_DAY = 702_249

    /**
     * The date that the pagination for the Daf Yomi *Maseches Shekalim* changed to use the commonly used Vilna
     * Shas pagination from the no longer commonly available Zhitomir / Slavuta Shas used by Rabbi Meir Shapiro: June 24, 1975.
     */
    private const val SHEKALIM_CHANGE_DAY = 721_163

    private const val SHEKALIM = 4

    /** The number of *daf* per *masechta*. Those of *Shekalim* were 13 in the first seven cycles. */
    private val BLATT_PER_MASECHTA = intArrayOf(
        64, 157, 105, 121, 22, 88, 56, 40, 35, 31, 32, 29, 27, 122, 112, 91, 66, 49, 90, 82,
        119, 119, 176, 113, 24, 49, 76, 14, 120, 110, 142, 61, 34, 34, 28, 22, 4, 9, 5, 73
    )

    /**
     * Returns the [Daf Yomi](http://en.wikipedia.org/wiki/Daf_yomi) [Bavli](http://en.wikipedia.org/wiki/Talmud) [Daf] for a given date. The first Daf Yomi cycle
     * started on Rosh Hashana 5684 (September 11, 1923) and calculations prior to this date will result in an
     * IllegalArgumentException thrown. For historical calculations (supported by this method), it is important to note
     * that a change in length of the cycle was instituted starting in the eighth Daf Yomi cycle beginning on June 24,
     * 1975. The Daf Yomi Bavli cycle has a single masechta of the Talmud Yerushalmi - Shekalim as part of the cycle.
     * Unlike the Bavli where the number of daf per masechta was standardized since the original [Bomberg Edition](http://en.wikipedia.org/wiki/Daniel_Bomberg) published from 1520 - 1523, there is no
     * uniform page length in the Yerushalmi. The early cycles had the Yerushalmi Shekalim length of 13 days following the
     * [Slavuta/Zhytomyr](https://he.wikipedia.org/wiki/%D7%93%D7%A4%D7%95%D7%A1_%D7%A1%D7%9C%D7%90%D7%95%D7%95%D7%99%D7%98%D7%90)
     * Shas used by [Rabbi Meir Shapiro](http://en.wikipedia.org/wiki/Meir_Shapiro). With the start of the eighth Daf Yomi
     * cycle beginning on June 24, 1975 the length of the Yerushalmi Shekalim was changed from 13 to 22 daf to follow
     * the [Vilna Shas](https://en.wikipedia.org/wiki/Vilna_Edition_Shas) that is in common use today.
     *
     * @param jewishCalendar
     * The JewishCalendar date for calculation. TODO: this can be changed to use a regular GregorianCalendar since
     * there is nothing specific to the JewishCalendar in this class.
     * @return the [Daf].
     *
     * @throws IllegalArgumentException
     * if the date is prior to the September 11, 1923 start date of the first Daf Yomi cycle
     */
    fun getDafYomiBavli(jewishCalendar: JewishCalendar): Daf? {
        val day = jewishCalendar.absDate
        require(day >= START_DAY) {
            "${jewishCalendar.gregorianLocalDate} is prior to organized Daf Yomi Bavli cycles that started on 1923-09-11"
        }
        val isVilnaShekalim = day >= SHEKALIM_CHANGE_DAY
        var dafNo = if (isVilnaShekalim) (day - SHEKALIM_CHANGE_DAY) % 2711 else (day - START_DAY) % 2702
        for (masechta in BLATT_PER_MASECHTA.indices) {
            // The first daf is numbered 2
            val dafCount = (if (masechta == SHEKALIM && !isVilnaShekalim) 13 else BLATT_PER_MASECHTA[masechta]) - 1
            if (dafNo < dafCount) {
                // Kinnim, Tamid and Midos are printed after Meilah and continue its numbering
                val firstDaf = when (masechta) {
                    36 -> 23
                    37 -> 26
                    38 -> 34
                    else -> 2
                }
                return Daf(masechta, firstDaf + dafNo)
            }
            dafNo -= dafCount
        }
        return null
    }
}
