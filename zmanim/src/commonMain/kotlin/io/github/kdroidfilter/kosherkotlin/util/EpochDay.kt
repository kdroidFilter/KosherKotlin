package io.github.kdroidfilter.kosherkotlin.util

import kotlinx.datetime.LocalDate
import kotlinx.datetime.number

/** [LocalDate.toEpochDays], in an Int: JavaScript is slow with the Long that it returns. */
internal fun LocalDate.toEpochDay(): Int {
    val month = month.number
    val yearsBefore = year - 1
    val isLeapYear = year % 4 == 0 && (year % 100 != 0 || year % 400 == 0)
    val daysBeforeYear = yearsBefore * 365 + yearsBefore.floorDiv(4) - yearsBefore.floorDiv(100) + yearsBefore.floorDiv(400)
    val daysBeforeMonth = (367 * month - 362) / 12 + if (month <= 2) 0 else if (isLeapYear) -1 else -2
    return daysBeforeYear + daysBeforeMonth + day - 719_163
}
