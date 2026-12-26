package com.nexo.community

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoContentModerationUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun videoReport() = NexoContentModerationReport(
        reportId = "video-report-1",
        reporterId = "reporter-1",
        reportedUserId = "creator-1",
        postId = "reel-post-1",
        attachmentId = "video-attachment-1",
        reason = "spam",
        details = "This uploaded video is spam.",
        contentSnapshot = "Reported Reel caption",
        attachmentFileName = "clip.mp4",
        attachmentMimeType = "video/mp4",
        status = "pending",
        createdAt = "2026-12-06T08:00:00Z"
    )

    @Test
    fun videoAttachmentReportShowsMp4MetadataAndContentSnapshot() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoContentModerationDialog(
                    onDismiss = {},
                    loadReportsPage = { _, _, _ ->
                        if (attempts >= 2) Result.success(emptyList())
                        else Result.success(listOf(videoReport()))
                    },
                    reviewReportAction = { _, _, _ -> Result.success(true) }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Video attachment report · spam · pending").assertIsDisplayed()
        composeRule.onNodeWithText("Reported Reel caption").assertIsDisplayed()
        composeRule.onNodeWithText("clip.mp4 · video/mp4").assertIsDisplayed()
        composeRule.onNodeWithText("Reporter details: This uploaded video is spam.").assertIsDisplayed()
    }

    @Test
    fun contentReportCanBeResolvedAndQueueRefreshes() {
        var reviewStatus = ""
        var resolutionNote = ""
        var loadCount = 0
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoContentModerationDialog(
                    onDismiss = {},
                    loadReportsPage = { _, _, _ ->
                        loadCount++
                        if (loadCount == 1) Result.success(listOf(videoReport()))
                        else Result.success(emptyList())
                    },
                    reviewReportAction = { _, status, note ->
                        reviewStatus = status
                        resolutionNote = note
                        Result.success(true)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Moderator note (optional)")
            .performTextInput("Reviewed against the community rules.")
        composeRule.onNodeWithText("Resolve").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.runOnIdle {
            assertEquals("resolved", reviewStatus)
            assertEquals("Reviewed against the community rules.", resolutionNote)
            assertEquals(2, loadCount)
        }
        composeRule.onNodeWithText("Queue is clear").assertIsDisplayed()
        composeRule.onNodeWithText("Reported Reel caption").assertDoesNotExist()
    }

    @Test
    fun failedContentReviewKeepsReportAndAllowsRetry() {
        var attempts = 0
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoContentModerationDialog(
                    onDismiss = {},
                    loadReportsPage = { _, _, _ -> Result.success(listOf(videoReport())) },
                    reviewReportAction = { _, _, _ ->
                        attempts++
                        if (attempts == 1) Result.failure(IllegalStateException("Temporary review failure"))
                        else Result.success(true)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Resolve").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary review failure").assertIsDisplayed()
        composeRule.onNodeWithText("Reported Reel caption").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertDoesNotExist()

        composeRule.onNodeWithText("Resolve").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(2, attempts)
        composeRule.onNodeWithText("Queue is clear").assertIsDisplayed()
    }
}
