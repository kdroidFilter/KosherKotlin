package io.github.kdroidfilter.kosherkotlin.golden

/** The cases that are compared with KosherJava: the same ones are run on it, by `KosherJavaGoldenDataTest`, and on every target. */
internal class ZmanimCase(
    val place: Place,
    val calculator: String,
    val isElevationUsed: Boolean,
    val isApparentSolarRadiusUsed: Boolean,
    val year: Int,
    val month: Int,
    val day: Int,
)

internal enum class Place(val latitude: Double, val longitude: Double, val elevation: Double, val timeZone: String) {
    JERUSALEM(31.778, 35.2354, 800.0, "Asia/Jerusalem"),
    NEW_YORK(40.7128, -74.006, 10.0, "America/New_York"),
    PARIS(48.8566, 2.3522, 35.0, "Europe/Paris"),
    MELBOURNE(-37.8136, 144.9631, 30.0, "Australia/Melbourne"),
    QUITO(-0.1807, -78.4678, 2850.0, "America/Guayaquil"),
    APIA(-13.8333, -171.7667, 100.0, "Pacific/Apia"), // west of the antimeridian, but on the dates of the east
    KIRITIMATI(1.8721, -157.4278, 0.0, "Pacific/Kiritimati"),
    TROMSO(69.6492, 18.9553, 50.0, "Europe/Oslo"), // without a sunrise in winter, nor a sunset in summer
}

internal val ZMANIM_CASES: List<ZmanimCase> = buildList {
    val dates = listOf(intArrayOf(2026, 3, 20), intArrayOf(2026, 6, 21), intArrayOf(2027, 4, 21), intArrayOf(2028, 10, 5), intArrayOf(2030, 12, 21))
    for (place in Place.entries) for (calculator in listOf("NOAA", "SPA", "SunTimes")) {
        if (place == Place.TROMSO && calculator == "SunTimes") continue // KosherJava throws a NullPointerException
        for ((year, month, day) in dates) {
            val index = size
            add(ZmanimCase(place, calculator, index % 2 == 0, index % 3 == 0, year, month, day))
        }
    }
}

/** The years of which every day is compared: 1923 and 1980 are the starts of the daf yomi, and 2009 has *Birkas Hachamah*. */
internal val CALENDAR_YEARS = listOf(2, 1000, 1899, 1923, 1975, 1980, 2009, 2024, 2025, 2026, 2027, 2028, 2029, 2030, 2031, 2100, 3000)

/** The hash of many results, in Ints that overflow in the same way on every target. */
internal class Checksum {
    var value = 17
        private set

    fun add(int: Int) {
        value = value * 31 + int
    }

    fun add(text: String) {
        for (char in text) add(char.code)
        add(text.length)
    }
}

/** The same pseudo-random numbers on every target. */
internal class Lcg(private var state: Int) {
    fun next(until: Int): Int {
        state = state * 1_103_515_245 + 12_345
        return (state ushr 8) % until
    }
}

internal val DATE_OPERATIONS = listOf(
    "plusDays", "minusDays", "plusMonths", "minusMonths", "plusYears", "plusYearsAdarAleph", "minusYears", "minusYearsAdarAleph",
    "setJewishMonth", "setJewishYear",
)
