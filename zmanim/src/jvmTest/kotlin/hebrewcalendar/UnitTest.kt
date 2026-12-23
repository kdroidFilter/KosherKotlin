package hebrewcalendar

import io.github.kdroidfilter.kosherkotlin.ComprehensiveZmanimCalendar
import io.github.kdroidfilter.kosherkotlin.metadata.ZmanAuthority
import io.github.kdroidfilter.kosherkotlin.metadata.ZmanType
import kotlinx.datetime.LocalDate
import org.junit.Test

class UnitTest {
    @Test
    fun fixedLocalChatzosWorksInAllRegions() {
        for (location in TestHelper.allLocations) {
            val noElevationk = ComprehensiveZmanimCalendar(location, LocalDate(2026, 3, 1))
            val elevationk = ComprehensiveZmanimCalendar(location, LocalDate(2026, 3, 1)).also { it.isUseElevation = true }
            assert(noElevationk.minchaGedolaGRA.momentOfOccurrence != null) { "Mincha gedolah failed for no elevation in $location" }
            assert(elevationk.minchaGedolaGRA.momentOfOccurrence != null) { "Mincha gedolah failed for elevation in $location" }
            assert(noElevationk.fixedLocalChatzosHayom.momentOfOccurrence != null) { "Fixed local chatzos failed for no elevation in $location" }
            assert(elevationk.fixedLocalChatzosHayom.momentOfOccurrence != null) { "Fixed local chatzos failed for elevation in $location" }
        }
    }

    @Test
    fun alosIsNeverAfterSunrise() {
        // They define a start for the days without a sunrise
        val polarAuthorities = listOf(ZmanAuthority.BEN_ISH_CHAI, ZmanAuthority.TESHUVOS_VEHANHAGOS)
//        for (location in listOf(TestHelper.arcticNunavut)) {
//            val elevation = com.kosherjava.zmanim.ComplexZmanimCalendar(location.toJava())
//                .apply { isUseElevation = true }
//            val noElevation = com.kosherjava.zmanim.ComplexZmanimCalendar(location.toJava())
//                .apply { isUseElevation = false }
//            val noElevationKotlin = ComplexZmanimCalendar(location)
//                .apply { isUseElevation = false }
//
//
//            var date = java.time.LocalDate.of(1, 9, 8)
//            val year6000 = HebrewLocalDate(6000, io.github.kdroidfilter.kosherkotlin.hebrewcalendar.HebrewMonth.TISHREI, 1).toLocalDateGregorian().toJavaLocalDate()
//            val midnight = java.time.LocalTime.of(0, 0, 0)
//
//            val dateTime = java.time.LocalDateTime.of(date, midnight)
//            noElevationKotlin.localDateTime = dateTime.toKotlinLocalDateTime()
//            noElevation.calendar =
//                java.util.Calendar.getInstance(location.timeZone.toJava()).apply {
//                    set(java.util.Calendar.YEAR, dateTime.year)
//                    set(java.util.Calendar.MONTH, dateTime.month.value + 1)
//                    set(java.util.Calendar.DAY_OF_MONTH, dateTime.dayOfMonth)
//                }
//            elevation.calendar = java.util.Calendar.getInstance(location.timeZone.toJava()).apply {
//                set(java.util.Calendar.YEAR, dateTime.year)
//                set(java.util.Calendar.MONTH, dateTime.month.value + 1)
//                set(java.util.Calendar.DAY_OF_MONTH, dateTime.dayOfMonth)
//            }
//            while (date < year6000) {
//                if (date.year % 500 == 0 && date.monthValue == 1 && date.dayOfMonth == 1) println("Computing $date for ${location.locationName}")
////            n.localDateTime = dateTime
////            elevation.localDateTime = dateTime
//
//                val sunrise = mapOf(
//                    elevation.sunrise to "elevation.sunrise",
//                    elevation.seaLevelSunrise to "elevation.seaLevelSunrise",
//                    noElevation.sunrise to "noElevation.sunrise",
//                    noElevation.seaLevelSunrise to "noElevation.seaLevelSunrise",
//                )
//                val alos = mapOf(
//                    elevation.alos60 to "elevation.alos60",
//                    noElevation.alos60 to "noElevation.alos60",
//                    elevation.alos72Zmanis to "elevation.alos72Zmanis",
//                    noElevation.alos72Zmanis to "noElevation.alos72Zmanis",
//                    elevation.alos96 to "elevation.alos96",
//                    noElevation.alos96 to "noElevation.alos96",
//                    elevation.alos90Zmanis to "elevation.alos90Zmanis",
//                    noElevation.alos90Zmanis to "noElevation.alos90Zmanis",
//                    elevation.alos96Zmanis to "elevation.alos96Zmanis",
//                    noElevation.alos96Zmanis to "noElevation.alos96Zmanis",
//                    elevation.alos90 to "elevation.alos90",
//                    noElevation.alos90 to "noElevation.alos90",
//                    elevation.alos120 to "elevation.alos120",
//                    noElevation.alos120 to "noElevation.alos120",
//                    elevation.alos120Zmanis to "elevation.alos120Zmanis",
//                    noElevation.alos120Zmanis to "noElevation.alos120Zmanis",
//                    elevation.alos26Degrees to "elevation.alos26Degrees",
//                    noElevation.alos26Degrees to "noElevation.alos26Degrees",
//                    elevation.alos18Degrees to "elevation.alos18Degrees",
//                    noElevation.alos18Degrees to "noElevation.alos18Degrees",
//                    elevation.alos19Degrees to "elevation.alos19Degrees",
//                    noElevation.alos19Degrees to "noElevation.alos19Degrees",
//                    elevation.alos19Point8Degrees to "elevation.alos19Point8Degrees",
//                    noElevation.alos19Point8Degrees to "noElevation.alos19Point8Degrees",
//                    elevation.alos16Point1Degrees to "elevation.alos16Point1Degrees",
//                    noElevation.alos16Point1Degrees to "noElevation.alos16Point1Degrees",
//                )
//                if(noElevationKotlin.alos72Zmanis.momentOfOccurrence?.let {a ->
//                        noElevationKotlin.sunrise?.let { s ->
//                            a > s
//                        }
//                    } == true) println("Kotlin alos 72 zmanis (${noElevationKotlin.alos72Zmanis.momentOfOccurrence}) is after sunrise (${noElevationKotlin.sunrise})")
//                for (a in alos.keys)
//                    for (s in sunrise.keys)
//                        assert(
//                            a
//                                ?.let {
//                                    s?.let { it1 ->
//                                        it > s
//                                    }
//                                }
//                                .let {
//                                    it == false || it == null
//                                }
//                                .also {
//                                    if (!it) println("Alos after sunrise in ${location.locationName} on ${noElevation.calendar.toInstant()}: ${alos[a]}($a) > ${sunrise[s]}($s)")
//                                }
//                        )
//                date = date.plusDays(1L)
//                noElevationKotlin.localDateTime = date.toKotlinLocalDate().atStartOfDayIn(location.timeZone).toLocalDateTime(location.timeZone)
//                noElevation.calendar.add(Calendar.DAY_OF_MONTH, 1)
//                elevation.calendar.add(Calendar.DAY_OF_MONTH, 1)
//            }
//        }
        for (location in TestHelper.allLocations) {
            val noElevation = ComprehensiveZmanimCalendar(location, LocalDate(2026, 3, 1))
            val elevation = ComprehensiveZmanimCalendar(location, LocalDate(2026, 3, 1)).also { it.isUseElevation = true }
            val cals = listOf(elevation, noElevation)
            val alos = cals.flatMap { it.allZmanim.filter { it.definition.type == ZmanType.ALOS } }
            val sunrise = cals.flatMap { it.allZmanim.filter { it.definition.type == ZmanType.HANAITZ && it.definition.calculationMethod !in polarAuthorities } }
            alos.forEach {
                for (zman in sunrise) {
                    if (it.momentOfOccurrence != null && zman.momentOfOccurrence != null)
                        assert(it.momentOfOccurrence!! < zman.momentOfOccurrence!!) { "Alos ($it) is after sunrise ($zman) in $location" }
                }
            }
        }
    }
}