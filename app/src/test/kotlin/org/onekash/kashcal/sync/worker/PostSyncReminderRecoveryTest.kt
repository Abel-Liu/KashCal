package org.onekash.kashcal.sync.worker

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PostSyncReminderRecoveryTest {
    @Test fun `recovery completes suspending work after the sync is cancelled`() = runBlocking {
        val committed = CompletableDeferred<Unit>()
        var repaired = false
        val sync = launch {
            try {
                committed.complete(Unit)
                awaitCancellation()
            } finally {
                recoverRemindersAfterSync {
                    delay(1)
                    repaired = true
                }
            }
        }
        committed.await()
        sync.cancelAndJoin()
        assertTrue(sync.isCancelled)
        assertTrue("Committed events need alarms even when REPLACE cancels the worker", repaired)
    }

    @Test fun `a no changes sync still runs recovery`() = runBlocking {
        var scans = 0
        recoverRemindersAfterSync { scans++ }
        assertEquals(1, scans)
    }

    @Test fun `recovery failure does not replace the sync result`() = runBlocking {
        recoverRemindersAfterSync { error("database temporarily unavailable") }
    }

    @Test fun `a cancelled recovery does not replace the sync result`() = runBlocking {
        recoverRemindersAfterSync { throw CancellationException("scan cancelled internally") }
    }

    @Test fun `recovery has a bounded cancellation resistant lifetime`() = runBlocking {
        var stopped = false
        recoverRemindersAfterSync(timeoutMillis = 10) {
            try { awaitCancellation() } finally { stopped = true }
        }
        assertTrue(stopped)
    }
}
