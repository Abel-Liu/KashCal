package org.onekash.kashcal.data.contacts

import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test
import org.onekash.kashcal.domain.generator.IcalDavRRuleEngine

class ContactLunarBirthdayRecurrenceTest {
    @Test fun recurrenceEngineExpandsExplicitLunarDatesWithoutGregorianDuplicates() {
        val birthday = requireNotNull(ContactLunarBirthday.parse("20000912"))
        val expanded = IcalDavRRuleEngine.expandToTimestamps(
            rrule = birthday.rrule,
            dtstartMs = birthday.startTs,
            rangeStartMs = midnight(2024, 1, 1),
            rangeEndMs = midnight(2028, 1, 1),
            timezone = "UTC",
            isAllDay = true,
            rdateStrings = birthday.rdate,
            exdateStrings = null,
        )
        assertEquals(
            listOf(midnight(2024, 9, 17), midnight(2025, 10, 6), midnight(2026, 9, 25), midnight(2027, 9, 15)),
            expanded,
        )
    }

    private fun midnight(year: Int, month: Int, day: Int): Long =
        LocalDate.of(year, month, day).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
}
