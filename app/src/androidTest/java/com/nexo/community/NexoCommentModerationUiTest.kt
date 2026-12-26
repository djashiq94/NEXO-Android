package com.nexo.community

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.onAllNodes
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoCommentModerationUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun report(index: Int) = NexoCommentModerationReport(
        reportId = "report-$index",
        reporterId = "reporter-$index",
        reportedUserId = "reported-user-$index",
        postId = "post-$index",
        commentId = "comment-$index",
        reason = "spam_scam",
        details = null,
        contentSnapshot = "Moderation report snapshot $index",
        status = "pending",
        createdAt = "2026-12-05T10:00:00Z"
    )

    @Test
    fun olderReportPageFailureKeepsQueueAndRetriesSameOffset() {
        val offsets = mutableListOf<Int>()
        val firstPage = (1..50).map(::report)

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoCommentModerationDialog(
                    onDismiss = {},
                    loadReportsPage = { _, limit, offset ->
                        offsets += offset
                        when (offset) {
                            0 -> Result.success(firstPage.take(limit))
                            50 -> if (offsets.count { it == 50 } == 1) {
                                Result.failure(IllegalStateException("Temporary older moderation page error"))
                            } else {
                                Result.success(emptyList())
                            }
                            else -> Result.success(emptyList())
                        }
                    },
                    reviewReportAction = { _, _, _ -> Result.success(true) }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onAllNodes(hasScrollToIndexAction()).onFirst().performScrollToIndex(50)
        composeRule.onNodeWithText("Load more reports").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary older moderation page error")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithText("Load more reports").assertDoesNotExist()

        composeRule.onNodeWithText("Moderation report snapshot 1")
            .performScrollTo()
            .assertIsDisplayed()

        composeRule.onNodeWithText("Try again")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary older moderation page error")
            .assertDoesNotExist()
        composeRule.onNodeWithText("Moderation report snapshot 1")
            .performScrollTo()
            .assertIsDisplayed()
        assertEquals(listOf(0, 50, 50), offsets)
    }

    @Test
    fun reviewFailureStaysAnActionErrorAndCanBeRetriedWithoutReloadingQueue() {
        var reviewAttempts = 0
        var pageLoads = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoCommentModerationDialog(
                    onDismiss = {},
                    loadReportsPage = { _, _, offset ->
                        pageLoads++
                        if (offset == 0) Result.success(listOf(report(1)))
                        else Result.success(emptyList())
                    },
                    reviewReportAction = { _, _, _ ->
                        reviewAttempts++
                        if (reviewAttempts == 1) {
                            Result.failure(IllegalStateException("Temporary moderation save error"))
                        } else {
                            Result.success(true)
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Resolve").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary moderation save error").assertIsDisplayed()
        composeRule.onNodeWithText("Moderation report snapshot 1").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertDoesNotExist()
        assertEquals(1, pageLoads)

        composeRule.onNodeWithText("Resolve").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary moderation save error").assertDoesNotExist()
        assertEquals(2, reviewAttempts)
        assertEquals(2, pageLoads)
    }
}
