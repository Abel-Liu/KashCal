package org.onekash.kashcal.sync.worker

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Repairs alarms from committed event data, even when WorkManager replaces this sync.
 * A pull can commit events and advance its sync token before the worker receives its
 * change list. The next pull then reports no changes, so that list cannot be the only
 * authority for scheduling reminders. Keep cleanup bounded and leave sync results alone.
 */
internal suspend fun recoverRemindersAfterSync(
    timeoutMillis: Long = 10_000,
    recover: suspend () -> Unit,
) {
    withContext(NonCancellable) {
        withTimeoutOrNull(timeoutMillis) {
            try {
                recover()
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // Foreground and hourly recovery will retry a failed scan.
            }
        }
    }
}
