package org.onekash.kashcal.data.contacts

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import org.onekash.kashcal.ui.util.ChineseLunarDate
import org.onekash.kashcal.ui.util.chineseLunarBirthdayDate
import org.onekash.kashcal.ui.util.chineseLunarDate

/** Realme/ColorOS type 1000 stores a converted Gregorian date when the year is known.
 * Without a year, 1900 is a sentinel and the month/day are already lunar.
 */
internal class ContactLunarBirthday private constructor(
    private val lunarDate: ChineseLunarDate,
    private val sourceDate: LocalDate,
) {
    val year: Int? get() = lunarDate.year.takeUnless { it == 1900 }
    val month: Int get() = lunarDate.month
    val day: Int get() = lunarDate.day

    val dates: List<LocalDate> by lazy {
        (maxOf(1901, year ?: 1901)..2100).mapNotNull { chineseLunarBirthdayDate(it, month, day) }
            .filter { it >= sourceDate }
    }
    val startTs: Long get() = dates.first().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    // Explicit dates provide all annual instances. A COUNT=1 rule marks this as a recurring
    // master for the existing generator without adding Gregorian annual birthdays.
    val rrule: String get() = "FREQ=YEARLY;COUNT=1"
    val rdate: String by lazy {
        dates.drop(1).joinToString(",") { it.format(DateTimeFormatter.BASIC_ISO_DATE) }
    }
    val description: String get() =
        (year?.let { "birthYear:$it\n" } ?: "") + "lunarBirthday:$month-$day"

    companion object {
        const val REALME_LUNAR_TYPE = 1000

        fun parse(value: String?): ContactLunarBirthday? {
            val text = value?.trim() ?: return null
            // Verified GT8 export: 19000906 means yearless lunar September 6.
            // Parse before LocalDate: lunar February 30 is valid, Gregorian February 30 is not.
            val compact = text.replace("-", "").replace("/", "")
            if (text.matches(Regex("1900(?:[0-9]{4}|-[0-9]{2}-[0-9]{2}|/[0-9]{2}/[0-9]{2})"))) {
                val month = compact.substring(4, 6).toInt()
                val day = compact.substring(6, 8).toInt()
                if (month !in 1..12 || day !in 1..30) return null
                return ContactLunarBirthday(ChineseLunarDate(1900, month, day), LocalDate.of(1901, 1, 1))
            }
            val date = runCatching {
                if (text.matches(Regex("[0-9]{8}"))) {
                    LocalDate.parse(text, DateTimeFormatter.BASIC_ISO_DATE)
                } else {
                    LocalDate.parse(text.replace('/', '-'), DateTimeFormatter.ISO_LOCAL_DATE)
                }
            }.getOrNull() ?: return null
            val lunar = chineseLunarDate(date) ?: return null
            // A full lunar year is required to reconstruct annual dates from the table.
            if (lunar.year !in 1901..2100) return null
            return ContactLunarBirthday(lunar, date)
        }

        /** Adjust only the formatter's year base; lunar age follows lunar, not civil, years. */
        fun birthYearForTitle(description: String?, occurrenceTs: Long, formatterYear: Int): Int? {
            val birthYear = description?.lineSequence()?.firstOrNull { it.startsWith("birthYear:") }
                ?.substringAfter(':')?.toIntOrNull() ?: return null
            if (!description.lineSequence().any { it.startsWith("lunarBirthday:") }) return birthYear
            val civilDate = Instant.ofEpochMilli(occurrenceTs).atZone(ZoneOffset.UTC).toLocalDate()
            val lunarYear = chineseLunarDate(civilDate)?.year ?: return birthYear
            return birthYear + formatterYear - lunarYear
        }
    }
}
