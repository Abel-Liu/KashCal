package org.onekash.kashcal.reminder.scheduler

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.onekash.kashcal.data.db.entity.ReminderStatus
import org.onekash.kashcal.domain.model.AccountProvider
import org.onekash.kashcal.reminder.ReminderAlarmFixture
import org.onekash.kashcal.reminder.ReminderAlarmFixture.Companion.DAY
import org.onekash.kashcal.reminder.ReminderAlarmFixture.Companion.HOUR
import org.onekash.kashcal.reminder.ReminderAlarmFixture.Companion.MINUTE
import org.onekash.kashcal.reminder.notification.ReminderNotificationManager
import org.onekash.kashcal.reminder.receiver.ReminderAlarmReceiver
import org.onekash.kashcal.sync.worker.recoverRemindersAfterSync
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** Real Room/AlarmManager scheduling and receiver handling; no live iCloud account required. */
@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class SyncedPostponedReminderTest {
    private lateinit var fixture: ReminderAlarmFixture

    @Before fun setup() = runBlocking {
        fixture = ReminderAlarmFixture(ApplicationProvider.getApplicationContext<Context>())
        fixture.seedCalendar()
        val account = fixture.database.accountsDao().getAllOnce().single()
        fixture.database.accountsDao().update(account.copy(provider = AccountProvider.ICLOUD))
    }

    @After fun teardown() = fixture.close()

    @Test fun `postponed three hours alerts five minutes before the new start`() = runBlocking {
        verifyPostponement(3 * HOUR, oldAlarmCancelled = false)
    }

    @Test fun `postponed one day alerts five minutes before the new start`() = runBlocking {
        verifyPostponement(DAY, oldAlarmCancelled = false)
    }

    @Test fun `cancelled sync after removing old alarm repairs three hour postponement`() = runBlocking {
        verifyPostponement(3 * HOUR, oldAlarmCancelled = true)
    }

    @Test fun `cancelled sync after removing old alarm repairs one day postponement`() = runBlocking {
        verifyPostponement(DAY, oldAlarmCancelled = true)
    }

    private suspend fun verifyPostponement(delayMs: Long, oldAlarmCancelled: Boolean) {
        val originalStart = System.currentTimeMillis() + DAY
        val event = fixture.insertEvent("Moved iCloud event", originalStart, listOf("-PT5M"))
        fixture.scheduler.scheduleUpcomingReminders()
        val oldReminderId = fixture.armedReminders().keys.single()
        val oldTrigger = originalStart - 5 * MINUTE
        assertEquals(oldTrigger, fixture.armedReminders()[oldReminderId])

        // The pull committed the new event/occurrence and sync token, but the worker has
        // not reached its change-list reminder step (or stopped halfway through it).
        val newStart = originalStart + delayMs
        val moved = event.copy(startTs = newStart, endTs = newStart + HOUR)
        fixture.database.eventsDao().update(moved)
        fixture.database.occurrencesDao().deleteForEvent(event.id)
        fixture.insertOccurrence(moved, newStart)
        if (oldAlarmCancelled) fixture.scheduler.reconcileRemindersForEvent(moved)

        // WorkManager REPLACE cancels a suspended worker after the pull commit.
        kotlinx.coroutines.coroutineScope {
            val committed = CompletableDeferred<Unit>()
            val sync = launch {
                try {
                    committed.complete(Unit)
                    awaitCancellation()
                } finally {
                    recoverRemindersAfterSync { fixture.scheduler.scheduleUpcomingReminders() }
                }
            }
            committed.await()
            sync.cancelAndJoin()
            assertTrue(sync.isCancelled)
        }
        // Retry reports no changes: another recovery must be safe and must not duplicate it.
        recoverRemindersAfterSync { fixture.scheduler.scheduleUpcomingReminders() }
        val trigger = newStart - 5 * MINUTE
        val newReminderId = fixture.armedReminders().filterValues { it == trigger }.keys.single()
        val row = fixture.reminderRow(newReminderId)!!
        assertEquals(newStart, row.occurrenceTime)
        assertEquals("-PT5M", row.reminderOffset)
        assertEquals(ReminderStatus.PENDING, row.status)

        val notifications = mockk<ReminderNotificationManager>(relaxed = true)
        coEvery { notifications.buildNotification(any(), any()) } returns mockk()
        every { notifications.postNotification(any(), any()) } returns 1
        val receiver = ReminderAlarmReceiver()
        if (!oldAlarmCancelled) {
            // The old alarm must be suppressed without taking away the newly armed one.
            ShadowSystemClock.advanceBy(Duration.ofMillis(oldTrigger - System.currentTimeMillis()))
            receiver.handleAlarm(fixture.scheduler, notifications, oldReminderId)
            verify(exactly = 0) { notifications.postNotification(any(), any()) }
            assertFalse(oldReminderId in fixture.armedReminders())
            assertEquals(trigger, fixture.armedReminders()[newReminderId])
        }
        ShadowSystemClock.advanceBy(Duration.ofMillis(trigger - System.currentTimeMillis()))
        assertTrue(fixture.scheduler.hasLiveOccurrenceForReminder(row))
        receiver.handleAlarm(fixture.scheduler, notifications, newReminderId)
        verify(exactly = 1) {
            notifications.postNotification(match { it.id == newReminderId && it.occurrenceTime == newStart }, any())
        }
        assertEquals(ReminderStatus.FIRED, fixture.reminderRow(newReminderId)?.status)
    }
}
