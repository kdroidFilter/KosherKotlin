package io.github.kdroidfilter.kosherkotlin

import io.github.kdroidfilter.kosherkotlin.util.toEpochDay
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class EpochDayTest {
    @Test
    fun epochDayIsThatOfKotlinxDatetime() {
        for (epochDay in -1_000_000..1_000_000 step 61) assertEquals(epochDay, LocalDate.fromEpochDays(epochDay).toEpochDay())
        for (epochDay in 10_000..12_000) assertEquals(epochDay, LocalDate.fromEpochDays(epochDay).toEpochDay())
    }
}
