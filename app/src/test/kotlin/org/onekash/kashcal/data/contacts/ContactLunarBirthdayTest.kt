package org.onekash.kashcal.data.contacts

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.*
import org.junit.Test
import org.onekash.kashcal.ui.util.ChineseLunarDate
import org.onekash.kashcal.ui.util.chineseLunarBirthdayDate
import org.onekash.kashcal.ui.util.chineseLunarDate

class ContactLunarBirthdayTest {
    @Test fun realmeYearlessBirthdayUsesLunarMonthAndDayWithoutAge() {
        val birthday = requireNotNull(ContactLunarBirthday.parse("19000906"))
        assertNull(birthday.year)
        assertEquals(9, birthday.month)
        assertEquals(6, birthday.day)
        assertEquals("lunarBirthday:9-6", birthday.description)
        assertTrue(birthday.dates.contains(LocalDate.of(2026, 10, 15)))
        assertEquals(birthday.dates, ContactLunarBirthday.parse("1900-09-06")?.dates)
        assertNull(ContactLunarBirthday.birthYearForTitle(birthday.description, birthday.startTs, 2026))
    }

    @Test fun yearlessBirthdayRejectsDaysOutsideLunarMonth() {
        assertNull(ContactLunarBirthday.parse("19000131"))
        assertNotNull(ContactLunarBirthday.parse("19000130"))
        assertNotNull(ContactLunarBirthday.parse("19000230"))
    }

    @Test fun realmeExportStoresConvertedGregorianDate() {
        val birthday = requireNotNull(ContactLunarBirthday.parse("20000912"))
        assertEquals(2000, birthday.year)
        assertEquals(8, birthday.month)
        assertEquals(15, birthday.day)
        assertEquals(birthday.dates, ContactLunarBirthday.parse("2000-09-12")?.dates)
        assertTrue(birthday.dates.contains(LocalDate.of(2025, 10, 6)))
        assertTrue(birthday.dates.contains(LocalDate.of(2026, 9, 25)))
        assertFalse(birthday.dates.contains(LocalDate.of(2025, 9, 12)))
        assertEquals("FREQ=YEARLY;COUNT=1", birthday.rrule)
        assertTrue(birthday.rdate.split(',').contains("20251006"))
        assertEquals(LocalDate.of(2000, 9, 12), birthday.dates.first())
    }

    @Test fun leapBirthdayUsesLeapMonthWhenPresentAndRegularMonthOtherwise() {
        val birthday = requireNotNull(ContactLunarBirthday.parse("20250725"))
        assertEquals(-6, birthday.month)
        assertEquals(LocalDate.of(2025, 7, 25), chineseLunarBirthdayDate(2025, -6, 1))
        assertEquals(LocalDate.of(2026, 7, 14), chineseLunarBirthdayDate(2026, -6, 1))
        assertEquals(1, birthday.dates.count { chineseLunarDate(it)?.year == 2026 })
    }

    @Test fun dayThirtyFallsBackToLastDayOfShortMonth() {
        assertEquals(LocalDate.of(2027, 2, 5), chineseLunarBirthdayDate(2026, 12, 30))
        assertEquals(LocalDate.of(2024, 2, 9), chineseLunarBirthdayDate(2023, 12, 30))
        assertEquals(LocalDate.of(2027, 2, 6), chineseLunarBirthdayDate(2027, 1, 1))
    }

    @Test fun lunarDecemberAgeUsesLunarYearEvenInJanuary() {
        val birthday = requireNotNull(ContactLunarBirthday.parse("20010109")) // lunar 2000-12-15
        val occurrence = LocalDate.of(2027, 1, 22)
        assertEquals(ChineseLunarDate(2026, 12, 15), chineseLunarDate(occurrence))
        val ts = occurrence.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        assertEquals(2001, ContactLunarBirthday.birthYearForTitle(birthday.description, ts, 2027))
        assertEquals(2000, ContactLunarBirthday.birthYearForTitle("birthYear:2000", ts, 2027))
    }

    @Test fun invalidDatesAreSkippedAndSchedulesStayWithinPublishedTable() {
        for (value in listOf(null, "", "not-a-date", "20270230", "--08-15", "19001231", "21010101")) {
            assertNull(value, ContactLunarBirthday.parse(value))
        }
        assertNull(chineseLunarBirthdayDate(2027, 0, 1))
        assertNull(chineseLunarBirthdayDate(2027, 1, 31))
        val birthday = requireNotNull(ContactLunarBirthday.parse("20000912"))
        assertTrue(birthday.dates.all { it.year in 1901..2100 })
        assertEquals(birthday.dates.size, birthday.dates.distinct().size)
    }

    @Test fun numericConversionRoundTripsEveryPublishedCivilDate() {
        var date = LocalDate.of(1901, 2, 19) // first complete lunar year in the table
        while (date < LocalDate.of(2101, 1, 1)) {
            val lunar = requireNotNull(chineseLunarDate(date))
            assertEquals(date.toString(), date, chineseLunarBirthdayDate(lunar.year, lunar.month, lunar.day))
            date = date.plusDays(1)
        }
    }
}
