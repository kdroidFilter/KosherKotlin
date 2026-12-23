package io.github.kdroidfilter.kosherkotlin

import io.github.kdroidfilter.kosherkotlin.metadata.ZmanDefinition
import io.github.kdroidfilter.kosherkotlin.metadata.ZmanType
import kotlin.time.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Duration

/**
 * This class represents a halachic moment in time or duration of time.
 * Some zmanim, like [sha'os zmaniyos][ZmanType.SHAA_ZMANIS], don't have a moment when they occur. Rather, they carry a value.
 * Others, like [sunset][ZmanType.SHKIAH] happen at a specific moment in time.
 * @param T the type of value that this zman represents ([Instant], [Duration], etc.). This is the type of the [value] property.
 * */
sealed class Zman<T>(
    open val definition: ZmanDefinition,
    protected val computeValue: () -> T,
): Comparable<Zman<T>> {
    /** The value, calculated the first time that it is read. */
    val value: T get() = lazyValue.value

    // Not a delegated property: JavaScript would create a reference to it at each read
    private val lazyValue = lazy(LazyThreadSafetyMode.PUBLICATION, computeValue)


    /**
     * This class represents a zman that has a moment in which it occurs.
     * @param momentOfOccurrence null if zman never occurs or does not apply (e.g. time to say kiddush levana after time
     * has passed). Some zmanim can occasionally not occur (e.g. sunrise in the Arctic Circle) - see [AstronomicalCalendar] for more details.
     * */
    data class DateBased(
        override val definition: ZmanDefinition,
        private val computeInstant: () -> Instant?,
    ) : Zman<Instant?>(definition, computeInstant) {
        val momentOfOccurrence: Instant? get() = value
        override fun compareTo(other: Zman<Instant?>): Int {
            if(this === other) return 0
            //null goes at the beginning
            return compareValues(momentOfOccurrence, (other as DateBased).momentOfOccurrence)
        }
    }

    /**
     * This class represents a zman which simply carries a datetime-less value.
     *
     * The duration of the *zman* is a [temporal hour][AstronomicalCalendar.temporalHour] (or the various
     * *shaah zmanis* base times such as [*shaah Zmanis GRA*][ZmanimCalendar.shaahZmanisGRA] or
     * [*shaah Zmanis 16.1˚*][ComprehensiveZmanimCalendar.shaahZmanis16Point1Degrees]). It is null on the days whose start
     * or end does not occur, as near the poles.
     * */
    data class ValueBased(
        override val definition: ZmanDefinition,
        private val computeDuration: () -> Duration?,
    ) : Zman<Duration?>(definition, computeDuration) {
        val duration: Duration? get() = value

        override fun compareTo(other: Zman<Duration?>): Int {
            if (this === other) return 0
            //null goes at the beginning
            return compareValues(duration, (other as ValueBased).duration)
        }
    }

    fun formatted(tz: TimeZone) = formatted(tz, definition.toString())
    fun formatted(tz: TimeZone, inEnglish: Boolean) = formatted(tz, definition.toString()/*.format(inEnglish)*/)
    fun formatted(tz: TimeZone, opinion: String) = opinion +
            if (this is ValueBased) (this.duration?.toString() ?: "N/A")
            else {
                (this as DateBased)
                    .momentOfOccurrence
                    ?.toLocalDateTime(tz)
                    ?.time
                    ?.let {
                        "${(if(it.hour == 0) 12 else if(it.hour <= 12) it.hour else it.hour - 12).pad()}:${it.minute.pad()}:${it.second.pad()} ${if (it.hour < 12) "AM" else "PM"}"
                    }
                    ?: "N/A"
            }
    private fun Int.pad() = toString().padStart(2,'0')
}
