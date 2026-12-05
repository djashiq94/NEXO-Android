package com.nexo.community

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoStoriesUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun videoStory() = NexoStoryRow(
        storyId = "story-id",
        userId = "author-id",
        firstName = "Story",
        lastName = "Author",
        username = "storyauthor",
        storyType = "video",
        caption = "A short story",
        mediaPath = "author-id/story-id/video.mp4",
        mimeType = "video/mp4",
        visibility = "friends",
        createdAt = "2026-12-05T10:00:00Z",
        expiresAt = "2026-12-06T10:00:00Z",
        viewedByMe = false,
        viewCount = 0L
    )

    @Test
    fun storyMediaFailureCanBeRetried() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryViewerDialog(
                    stories = listOf(videoStory()),
                    currentUserId = "viewer-id",
                    onDismiss = {},
                    onMarkViewed = {},
                    onDelete = {},
                    onLoadMedia = {
                        attempts += 1
                        if (attempts == 1) {
                            throw IllegalStateException("Temporary story media error")
                        }
                        "https://example.com/video.mp4"
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary story media error").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Play video").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary story media error").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test
    fun storyStillOpensWhenViewTrackingFails() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryViewerDialog(
                    stories = listOf(videoStory()),
                    currentUserId = "viewer-id",
                    onDismiss = {},
                    onMarkViewed = {
                        throw IllegalStateException("View tracking unavailable")
                    },
                    onDelete = {},
                    onLoadMedia = { "https://example.com/video.mp4" }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Play video").assertIsDisplayed()
        composeRule.onNodeWithText("This story view could not be recorded.").assertIsDisplayed()
    }
}
