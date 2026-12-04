package org.onekash.kashcal.reminder.recovery

import dagger.Lazy
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.mockk
import io.mockk.unmockkAll
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.fail
import org.junit.Test
import org.onekash.kashcal.domain.coordinator.EventCoordinator
import org.onekash.kashcal.reminder.device.DeviceCalendarReminderScheduler
import org.onekash.kashcal.reminder.scheduler.ReminderScheduler

class ForegroundReminderRecoveryTest {
    private val coordinator = mockk<EventCoordinator>(relaxed = true)
    private val scheduler = mockk<ReminderScheduler>(relaxed = true)
    private val deviceScheduler = mockk<DeviceCalendarReminderScheduler>(relaxed = true)
    private fun recovery() = ForegroundReminderRecovery(
        Lazy { coordinator }, Lazy { scheduler }, Lazy { deviceScheduler }
    )

    @After fun teardown() = unmockkAll()

    @Test fun `foreground extends occurrences then repairs Room and device alarms`() = runBlocking {
        recovery().recover(nowMs = 1_000L)
        coVerifyOrder {
            coordinator.ensureOccurrenceHorizon(1_000L)
            scheduler.scheduleUpcomingReminders()
            deviceScheduler.scheduleNextReminder()
        }
    }

    @Test fun `horizon failure does not prevent recovery of existing reminders`() = runBlocking {
        coEvery { coordinator.ensureOccurrenceHorizon(any()) } throws IllegalStateException("failed expansion")
        recovery().recover()
        coVerify(exactly = 1) { scheduler.scheduleUpcomingReminders() }
        coVerify(exactly = 1) { deviceScheduler.scheduleNextReminder() }
    }

    @Test fun `Room recovery failure does not prevent device reminders`() = runBlocking {
        coEvery { scheduler.scheduleUpcomingReminders() } throws IllegalStateException("database busy")
        recovery().recover()
        coVerify(exactly = 1) { deviceScheduler.scheduleNextReminder() }
    }

    @Test fun `cancellation propagates and releases recovery lock`() = runBlocking {
        val recovery = recovery()
        coEvery { coordinator.ensureOccurrenceHorizon(any()) } throws CancellationException("stopped")
        try {
            recovery.recover()
            fail("Cancellation must propagate")
        } catch (_: CancellationException) { }
        coVerify(exactly = 0) { scheduler.scheduleUpcomingReminders() }
        coEvery { coordinator.ensureOccurrenceHorizon(any()) } returns Unit
        recovery.recover()
        coVerify(exactly = 1) { scheduler.scheduleUpcomingReminders() }
    }

    @Test fun `overlapping resumes share one pass but next foreground recovers again`() = runBlocking {
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        var passes = 0
        coEvery { scheduler.scheduleUpcomingReminders() } coAnswers {
            passes++
            entered.complete(Unit)
            release.await()
            0
        }
        val recovery = recovery()
        val first = launch { recovery.recover() }
        entered.await()
        recovery.recover()
        assertEquals(1, passes)
        assertFalse(first.isCompleted)
        release.complete(Unit)
        first.join()
        recovery.recover()
        assertEquals(2, passes)
    }
}
