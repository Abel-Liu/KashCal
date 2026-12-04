package org.onekash.kashcal.reminder.worker

import android.content.Context
import android.util.Log
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import org.junit.After
import java.util.concurrent.TimeUnit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34])
class ReminderRefreshScheduleTest {
    @After fun teardown() = unmockkAll()

    @Test fun `scheduling updates existing installs to hourly recovery with battery protection`() {
        mockkStatic(WorkManager::class)
        mockkStatic(Log::class)
        every { Log.i(any(), any()) } returns 0
        val context = mockk<Context>()
        val manager = mockk<WorkManager>(relaxed = true)
        every { WorkManager.getInstance(context) } returns manager
        val request = slot<PeriodicWorkRequest>()
        every {
            manager.enqueueUniquePeriodicWork(
                ReminderRefreshWorker.WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, capture(request)
            )
        } returns mockk(relaxed = true)
        ReminderRefreshWorker.schedule(context)
        assertTrue(request.captured.workSpec.constraints.requiresBatteryNotLow())
        assertEquals(TimeUnit.HOURS.toMillis(1), request.captured.workSpec.intervalDuration)
    }
}
