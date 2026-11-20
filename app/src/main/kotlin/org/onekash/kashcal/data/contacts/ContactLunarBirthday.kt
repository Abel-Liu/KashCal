package org.onekash.kashcal.data.contacts

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import org.onekash.kashcal.ui.util.ChineseLunarDate
import org.onekash.kashcal.ui.util.chineseLunarBirthdayDate
import org.onekash.kashcal.ui.util.chineseLunarDate

/** Realme/ColorOS type 1000 stores the Gregorian equivalent of the original lunar birthday. */
internal class ContactLunarBirthday private constructor(
    private val lunarDate: ChineseLunarDate,
    private val sourceDate: LocalDate,
) {
    val year: Int get() = lunarDate.year
    val month: Int get() = lunarDate.month
    val day: Int get() = lunarDate.day

    val dates: List<LocalDate> by lazy {
        (maxOf(1901, year)..2100).mapNotNull { chineseLunarBirthdayDate(it, month, day) }
            .filter { it >= sourceDate }
    }
    val startTs: Long get() = dates.first().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    // Explicit dates provide all annual instances. A COUNT=1 rule marks this as a recurring
    // master for the existing generator without adding Gregorian annual birthdays.
    val rrule: String get() = "FREQ=YEARLY;COUNT=1"
    val rdate: String by lazy {
        dates.drop(1).joinToString(",") { it.format(DateTimeFormatter.BASIC_ISO_DATE) }
    }
    val description: String get() = "birthYear:$year\nlunarBirthday:$month-$day"

    companion object {
        const val REALME_LUNAR_TYPE = 1000

        fun parse(value: String?): ContactLunarBirthday? {
            val text = value?.trim() ?: return null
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
