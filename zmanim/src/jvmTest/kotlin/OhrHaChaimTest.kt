import io.github.kdroidfilter.kosherkotlin.ComprehensiveZmanimCalendar
import io.github.kdroidfilter.kosherkotlin.Zman
import io.github.kdroidfilter.kosherkotlin.util.GeoLocation
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** The zmanim of the לוח המאור אור החיים, the luach Rabbi Ovadia Yosef used. */
class OhrHaChaimTest {

    private val bneiBrak = GeoLocation("Bnei Brak", 32.0853, 34.8338, 40.0, TimeZone.of("Asia/Jerusalem"))

    private fun calendar(day: String) =
        ComprehensiveZmanimCalendar(location = bneiBrak, date = LocalDate.parse(day), useElevation = true)

    private val Zman.DateBased.at: Instant get() = momentOfOccurrence!!

    private fun assertSame(expected: Instant, actual: Instant, message: String? = null) =
        assertTrue((expected - actual).absoluteValue < 1.milliseconds, "$message: $expected instead of $actual")

    @Test
    fun zmanimAreFractionsOfTheGraDay() {
        for (day in listOf("2026-01-15", "2026-06-21", "2026-12-21")) {
            val c = calendar(day)
            val shaah = c.shaahZmanisGra.duration!!
            val sunrise = c.sunrise!!
            val sunset = c.sunset!!

            assertSame(sunrise - shaah * 1.1, c.misheyakir66MinutesZmanis.at, day)
            assertSame(sunrise - shaah, c.misheyakir60MinutesZmanis.at, day)
            assertSame(sunset + shaah * 0.225, c.tzais13Point5MinutesZmanis.at, day)
            assertSame(sunset + 20.minutes, c.tzais20.at, day)
            assertSame(
                c.chatzosHayom.at + maxOf(30.minutes, shaah / 2),
                c.minchaGedolaOhrHaChaim.at,
                day,
            )
            assertSame(
                c.tzais13Point5MinutesZmanis.at - shaah * 1.25,
                c.plagHaminchaYalkutYosef.at,
                day,
            )
        }
    }

    @Test
    fun dayIsOrdered() {
        for (day in listOf("2026-01-15", "2026-06-21", "2026-12-21")) {
            val c = calendar(day)
            val order = listOf(
                c.alos72Zmanis.at, c.misheyakir66MinutesZmanis.at, c.misheyakir60MinutesZmanis.at, c.sunrise!!,
                c.sofZmanShmaGRA.at, c.chatzos.at, c.minchaGedolaOhrHaChaim.at, c.minchaKetana.at,
                c.plagHaminchaYalkutYosef.at, c.sunset!!, c.tzais13Point5MinutesZmanis.at,
                c.tzais20.at, c.tzais72Zmanis.at,
            )
            assertTrue(order.zipWithNext().all { (a, b) -> a < b }, "$day: $order")
        }
    }

    @Test
    fun chametzZmanimOnlyOnErevPesach() {
        val erevPesach = calendar("2026-04-01")
        val shaah = erevPesach.shaahZmanis72MinutesZmanis.duration!!
        assertSame(
            erevPesach.alos72Zmanis.at + shaah * 5,
            erevPesach.sofZmanBiurChametzMGA72MinutesZmanis.at,
        )
        assertEquals(
            erevPesach.sofZmanTfilaMGA72MinutesZmanis.at,
            erevPesach.sofZmanAchilasChametzMGA72MinutesZmanis.at,
        )
        assertEquals(null, calendar("2026-04-05").sofZmanBiurChametzMGA72MinutesZmanis.momentOfOccurrence)
    }
}
