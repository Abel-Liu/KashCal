package org.onekash.kashcal.util

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.onekash.kashcal.data.calendar_provider.parseDurationMs

class CalendarDurationParsingTest {
    @Test fun secondsOnlyProviderDurationKeepsOneHour() {
        assertEquals(3_600_000L, DateTimeUtils.parseDurationToMillis("P3600S"))
    }
    @Test fun secondsOnlyDurationKeepsNinetyMinutesAndSeconds() {
        assertEquals(5_400_000L, DateTimeUtils.parseDurationToMillis("P5400S"))
        assertEquals(45_000L, DateTimeUtils.parseDurationToMillis("P45S"))
    }
    @Test fun standardDurationsRemainUnchanged() {
        for ((text, expected) in mapOf("PT1H" to 3_600_000L, "PT1H30M" to 5_400_000L,
            "P1D" to 86_400_000L, "P2W" to 1_209_600_000L, "P1DT2H" to 93_600_000L)) {
            assertEquals(text, expected, DateTimeUtils.parseDurationToMillis(text))
        }
    }
    @Test fun zeroSecondsIsAnActualZeroLength() {
        assertEquals(0L, DateTimeUtils.parseDurationToMillis("P0S"))
    }
    @Test fun secondsOverflowIsRejected() {
        assertNull(DateTimeUtils.parseDurationToMillis("P9223372036854775807S"))
    }
    @Test fun providerEditAndSeriesOperationsAgreeOnSecondsDuration() {
        assertEquals(5_400_000L, parseDurationMs("P5400S", false))
        assertEquals(172_800_000L, parseDurationMs("P172800S", true))
    }
}
