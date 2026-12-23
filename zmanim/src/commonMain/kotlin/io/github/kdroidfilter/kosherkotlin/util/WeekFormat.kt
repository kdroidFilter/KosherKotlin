package io.github.kdroidfilter.kosherkotlin.util

import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate

/** The English names of the days of the week. */
object WeekFormat {
    fun interface Formatter {
        fun format(input: LocalDate): String

        fun format(dayOfWeek: DayOfWeek): String = format(LocalDate(2024, 1, 1 + dayOfWeek.ordinal))
    }

    private class NameFormatter(val names: Array<String>) : Formatter {
        override fun format(input: LocalDate): String = format(input.dayOfWeek)
        override fun format(dayOfWeek: DayOfWeek): String = names[dayOfWeek.ordinal]
    }

    private val NAMES = arrayOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")

    /** Monday, Tuesday... */
    val long: Formatter = NameFormatter(NAMES)

    /** Mon, Tue... */
    val short: Formatter = NameFormatter(Array(7) { NAMES[it].take(3) })

    val LocalDate.dayName: String get() = NAMES[dayOfWeek.ordinal]
}
