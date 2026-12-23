# Upgrading to 5.0

KosherKotlin 5.0 follows [KosherJava 3.1](https://github.com/KosherJava/zmanim), and the fixes that it has had since. The results are those of KosherJava on every target, which the tests check: see `KosherJavaGoldenTest`.

Most of the names of 4.x still work, and are deprecated: the IDE replaces them. The changes below are those that it can not make for you.

## Results that change

- **Calculations.** `NOAACalculator` iterates until the time of the event, and applies the same rounding as KosherJava. The *zmanim* move by up to 15 seconds.
- **Fixed local *chatzos*** is 12:00 in the local mean time: the 4.x versions were wrong by up to 4 minutes in some places.
- ***Alos* and *tzais* of a number of minutes** depend on the elevation when `isUseElevation` is set, as in KosherJava. `alos60` was wrong by up to 5 minutes.
- ***Tzais Geonim*** of 4.37° and 4.61° are now 4.42° and 4.66°.
- **`getSolarAzimuth`** was wrong. It now is the azimuth, clockwise from north.
- ***Tachanun*** at *mincha*, `isYomTov` and `yomTovIndex` are corrected on several dates. *Purim Meshulash* is a new index, `PURIM_MESHULASH`.
- ***Parshiyos*, holidays and *daf yomi*** have the spelling of KosherJava, such as בהעלתך, שושן פורים and Taanis.
- `HebrewDateFormatter` honors `isUseFinalFormLetters` and `isUseLongHebrewYears`, and formats the numbers from 0 to 999,999. The days of the week are Monday rather than MONDAY.

## Types that change

- `localDate` replaces `localDateTime`: only the date is used.
- `temporalHour`, `getTemporalHour` and `Zman.ValueBased.duration` are a `Duration?`, null when the sun does not rise or set, rather than milliseconds and `Long.MIN_VALUE`.
- `solarMidnight` is an `Instant?`, that of the sun. The *zman* is `chatzosHalayla`.
- `getSolarElevation` and `getSolarAzimuth` take an `Instant` and a `GeoLocation`, and are members of the calculators.
- `SpaCalculator` is now `SPACalculator`, as in KosherJava: the former name is a deprecated alias. `MeeusCalculator` is new.
- `adjustZenith` is protected. `getElevationAdjustment` is still public.
- `GeoLocation` is not a data class anymore. It still has `equals` and `copy`.
- `formatParshah` and `formatSpecialParshah` return an empty string rather than null.

## Dates

- `setJewishDate` and the constructors of `JewishDate` throw an `IllegalArgumentException` if the month does not have that day. They used to set the last one.
- `plusDays`, `plusMonths`, `plusYears` and their `minus` counterparts replace `forward` and `back`.
- The first date is January 1, 1 (18 *Teves*, 3761), rather than *Rosh Hashana* 3762.

## Removed

- `tzaisGeonim3Point65Degrees`, `tzaisGeonim3Point676Degrees` and `tzaisGeonim5Point88Degrees`, that KosherJava removed.
- `util.Time`: use a `Duration`.
- The dependency on `hebrewnumerals`. Add it to your project if you relied on it.

## Renamed *zmanim*

`ComplexZmanimCalendar` is now `ComprehensiveZmanimCalendar`. The former name is a deprecated alias.

| 4.x | 5.0 |
| --- | --- |
| `alos120` | `alos120Minutes` |
| `alos60` | `alos60Minutes` |
| `alos72` | `alos72Minutes` |
| `alos90` | `alos90Minutes` |
| `alos96` | `alos96Minutes` |
| `alosHashachar` | `alos16Point1Degrees` |
| `chatzos` | `chatzosHayom` |
| `fixedLocalChatzos` | `fixedLocalChatzosHayom` |
| `minchaGedola` | `minchaGedolaGRA` |
| `minchaGedolaGreaterThan30` | `minchaGedolaGRAGreaterThan30` |
| `minchaKetana` | `minchaKetanaGRA` |
| `plagAlos16Point1ToTzaisGeonim7Point083Degrees` | `plagAlos16Point1DegreesToTzaisGeonim7Point083Degrees` |
| `plagHamincha` | `plagHaminchaGRA` |
| `shaahZmanisAlos16Point1ToTzais3Point7` | `shaahZmanisAlos16Point1DegreesToTzaisGeonim3Point7Degrees` |
| `shaahZmanisAlos16Point1ToTzais3Point8` | `shaahZmanisAlos16Point1DegreesToTzaisGeonim3Point8Degrees` |
| `shaahZmanisGra` | `shaahZmanisGRA` |
| `shaahZmanisMGA` | `shaahZmanis72Minutes` |
| `sofZmanShmaAlos16Point1ToTzaisGeonim7Point083Degrees` | `sofZmanShmaAlos16Point1DegreesToTzaisGeonim7Point083Degrees` |
| `sofZmanShmaMGA` | `sofZmanShmaMGA72Minutes` |
| `sofZmanTfilaMGA` | `sofZmanTfilaMGA72Minutes` |
| `sofZmanTfilahAteretTorah` | `sofZmanTfilaAteretTorah` |
| `tzais` | `tzaisGeonim8Point5Degrees` |
| `tzais120` | `tzais120Minutes` |
| `tzais20` | `tzais20Minutes` |
| `tzais50` | `tzais50Minutes` |
| `tzais60` | `tzais60Minutes` |
| `tzais72` | `tzais72Minutes` |
| `tzais90` | `tzais90Minutes` |
| `tzais96` | `tzais96Minutes` |
