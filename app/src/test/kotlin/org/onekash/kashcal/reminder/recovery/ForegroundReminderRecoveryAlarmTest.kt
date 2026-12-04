package org.onekash.kashcal.reminder.recovery

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import dagger.Lazy
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.onekash.kashcal.data.db.entity.ReminderStatus
import org.onekash.kashcal.domain.coordinator.EventCoordinator
import org.onekash.kashcal.reminder.ReminderAlarmFixture
import org.onekash.kashcal.reminder.ReminderAlarmFixture.Companion.HOUR
import org.onekash.kashcal.reminder.device.DeviceCalendarReminderScheduler
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Reproduce opening the app two hours before an event, with no daily worker involved. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class ForegroundReminderRecoveryAlarmTest {
    private lateinit var fixture: ReminderAlarmFixture
    private lateinit var recovery: ForegroundReminderRecovery

    @Before fun setup() = runBlocking {
        fixture = ReminderAlarmFixture(ApplicationProvider.getApplicationContext<Context>())
        fixture.seedCalendar()
        recovery = ForegroundReminderRecovery(
            Lazy { mockk<EventCoordinator>(relaxed = true) },
            Lazy { fixture.scheduler },
            Lazy { mockk<DeviceCalendarReminderScheduler>(relaxed = true) },
        )
    }
    @After fun teardown() = fixture.close()

    @Test fun `foreground creates absent alarm for event two hours away`() = runBlocking {
        val start = System.currentTimeMillis() + 2 * HOUR
        fixture.insertEvent("Meeting", start, listOf("PT0M"))
        assertTrue(fixture.armedReminders().isEmpty())
        recovery.recover()
        assertEquals(listOf(start), fixture.armedReminders().values.toList())
    }

    @Test fun `foreground restores lost alarm without duplicating its database row`() = runBlocking {
        val start = System.currentTimeMillis() + 2 * HOUR
        fixture.insertEvent("Meeting", start, listOf("PT0M"))
        recovery.recover()
        val original = fixture.armedReminders()
        fixture.clearAlarms()
        recovery.recover()
        recovery.recover()
        assertEquals(original, fixture.armedReminders())
        assertEquals(1, fixture.reminderRowCount())
    }

    @Test fun `foreground does not rearm dismissed or muted reminders`() = runBlocking {
        val start = System.currentTimeMillis() + 2 * HOUR
        val dismissed = fixture.insertEvent("Dismissed", start, listOf("PT0M"))
        fixture.insertReminderRow(dismissed, start, "PT0M", start, ReminderStatus.DISMISSED)
        val mutedCalendar = fixture.addCalendar("Muted")
        fixture.setMuted(mutedCalendar, true)
        fixture.insertEvent("Muted", start, listOf("PT0M"), calendarId = mutedCalendar)
        recovery.recover()
        assertTrue(fixture.armedReminders().isEmpty())
    }
}
