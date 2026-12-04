package org.onekash.kashcal.reminder.recovery

import dagger.Lazy
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import org.onekash.kashcal.domain.coordinator.EventCoordinator
import org.onekash.kashcal.reminder.device.DeviceCalendarReminderScheduler
import org.onekash.kashcal.reminder.scheduler.ReminderScheduler

/** Repairs imminent alarms on every foreground, independently of deferrable periodic work. */
@Singleton
class ForegroundReminderRecovery @Inject constructor(
    private val coordinator: Lazy<EventCoordinator>,
    private val scheduler: Lazy<ReminderScheduler>,
    private val deviceScheduler: Lazy<DeviceCalendarReminderScheduler>,
) {
    private val mutex = Mutex()

    /** Call off the main thread. Overlapping resumes coalesce; later resumes retry failures. */
    suspend fun recover(nowMs: Long = System.currentTimeMillis()) {
        if (!mutex.tryLock()) return
        try {
            // An expansion failure must not prevent re-arming already stored occurrences.
            recoverStep { coordinator.get().ensureOccurrenceHorizon(nowMs) }
            recoverStep {
                // The scan creates absent rows and re-arms pending rows even when their
                // system alarm disappeared. It also respects calendar mutes and declines.
                scheduler.get().scheduleUpcomingReminders()
            }
            recoverStep { deviceScheduler.get().scheduleNextReminder() }
        } finally {
            mutex.unlock()
        }
    }

    private suspend fun recoverStep(action: suspend () -> Unit) {
        try {
            action()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            // A failed source must not block the other reminders. The next foreground or
            // periodic refresh retries; cancellation still propagates above.
        }
    }
}
