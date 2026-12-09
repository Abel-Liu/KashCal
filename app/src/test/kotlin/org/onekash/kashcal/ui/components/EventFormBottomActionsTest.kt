package org.onekash.kashcal.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.onekash.kashcal.data.db.entity.Calendar
import org.onekash.kashcal.data.db.entity.Event
import org.onekash.kashcal.data.preferences.DefaultCalendar
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE, sdk = [34], qualifiers = "w360dp-h640dp-mdpi")
class EventFormBottomActionsTest {
    @get:Rule val rule = createComposeRule()
    private val event = Event(id = 42L, uid = "footer@test", calendarId = 1L, title = "Meeting",
        startTs = 1_798_192_800_000L, endTs = 1_798_196_400_000L, dtstamp = 0L)

    private fun render(edit: Boolean = true, source: Event = event, delete: suspend (Long, Long?) -> Result<Unit> = { _, _ -> Result.success(Unit) }) {
        rule.setContent {
            MaterialTheme {
                EventFormContent(
                    modifier = Modifier.fillMaxSize(), onSavingChange = {},
                    calendars = listOf(Calendar(id = 1L, accountId = 1L, caldavUrl = "local://test",
                        displayName = "Personal", color = 0xFF2196F3.toInt())),
                    calendarGroups = emptyList(), defaultCalendar = DefaultCalendar.Room(1L),
                    eventId = if (edit) event.id else null,
                    onLoadEvent = { source }, onDismiss = {}, onSave = { Result.success(event) },
                    onDelete = delete,
                )
            }
        }
        rule.waitForIdle()
    }

    @Test fun `edit actions stay side by side and fixed when fields scroll`() {
        render()
        val delete = rule.onNodeWithText("Delete Event").assertIsDisplayed()
        val save = rule.onNodeWithText("Save Event").assertIsDisplayed()
        val deleteBounds = delete.fetchSemanticsNode().boundsInRoot
        val saveBounds = save.fetchSemanticsNode().boundsInRoot
        assertTrue(deleteBounds.right <= saveBounds.left)
        assertEquals(deleteBounds.center.y, saveBounds.center.y, 1f)
        // Measure merged button nodes, not just the text glyphs.
        val deleteButton = rule.onNodeWithText("Delete Event").fetchSemanticsNode().boundsInRoot
        val saveButton = rule.onNodeWithText("Save Event").fetchSemanticsNode().boundsInRoot
        assertTrue(saveButton.width > deleteButton.width)
        rule.onNodeWithContentDescription("Notes", useUnmergedTree = true).performScrollTo()
        rule.waitForIdle()
        assertEquals(deleteBounds, delete.fetchSemanticsNode().boundsInRoot)
        assertEquals(saveBounds, save.fetchSemanticsNode().boundsInRoot)
    }

    @Test fun `fixed delete action calls existing handler without another confirmation`() {
        var deleted: Long? = null
        render(delete = { id, _ -> deleted = id; Result.success(Unit) })
        rule.onNodeWithText("Delete Event").assertIsDisplayed().performClick()
        rule.waitForIdle()
        assertEquals(event.id, deleted)
    }

    @Test fun `new events keep save without a delete action`() {
        render(edit = false)
        rule.onNodeWithText("Save Event").assertIsDisplayed()
        rule.onNodeWithText("Delete Event").assertDoesNotExist()
    }
    @Test fun `Outlook HTML notes render with a meeting join action in the editor`() {
        val html = "<p>Team discussion</p><a href=\"https://teams.microsoft.com/meet/123456789?p=secret\">Join meeting</a>"
        render(source = event.copy(description = html))
        rule.onNodeWithTag(MEETING_JOIN_ROW_TAG).performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Team discussion", substring = true)
            .performScrollTo().assertIsDisplayed()
        rule.onNodeWithText(html).assertDoesNotExist()
    }

}
