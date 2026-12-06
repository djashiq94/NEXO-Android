package com.nexo.community

import androidx.compose.ui.test.assertDoesNotExist
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoShortVideoCommentsUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun comment(
        id: String,
        body: String,
        createdAt: String
    ) = NexoPostComment(
        commentId = id,
        authorId = "comment-author",
        authorName = "Comment author",
        body = body,
        createdAt = createdAt
    )

    @Test
    fun olderCommentsFailurePreservesRowsAndRetriesTheSameCursor() {
        val firstComment = comment(
            id = "first-comment",
            body = "First page comment",
            createdAt = "2026-12-05T10:00:00Z"
        )
        val secondComment = comment(
            id = "second-comment",
            body = "Second page comment",
            createdAt = "2026-12-05T09:00:00Z"
        )
        val requestedCursors = mutableListOf<Pair<String?, String?>>()

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoShortVideoCommentsDialog(
                    postId = "short-video-post",
                    onDismiss = {},
                    onCommentAdded = {},
                    loadCommentPageAction = { _, afterCreatedAt, afterCommentId, _ ->
                        requestedCursors += afterCreatedAt to afterCommentId
                        when (requestedCursors.size) {
                            1 -> Result.success(
                                NexoPostCommentPage(
                                    comments = listOf(firstComment),
                                    hasMore = true,
                                    nextCursorCreatedAt = "2026-12-05T10:00:00Z",
                                    nextCursorCommentId = "first-comment"
                                )
                            )
                            2 -> Result.failure(
                                IllegalStateException("Temporary older comments error")
                            )
                            else -> Result.success(
                                NexoPostCommentPage(
                                    comments = listOf(secondComment),
                                    hasMore = false,
                                    nextCursorCreatedAt = null,
                                    nextCursorCommentId = null
                                )
                            )
                        }
                    },
                    toggleCommentReactionAction = { _, _ ->
                        Result.success(
                            NexoPostCommentReactionResult(
                                commentId = "first-comment",
                                reactionCount = 1,
                                viewerReaction = "like"
                            )
                        )
                    },
                    addCommentAction = { _, _ -> Result.success(Unit) },
                    addCommentReplyAction = { _, _, _ -> Result.success(Unit) }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Load older comments").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary older comments error").assertIsDisplayed()
        composeRule.onNodeWithText("First page comment").assertIsDisplayed()
        composeRule.onNodeWithText("Load older comments").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary older comments error").assertDoesNotExist()
        composeRule.onNodeWithText("First page comment").assertIsDisplayed()
        composeRule.onNodeWithText("Second page comment").assertIsDisplayed()
        assertEquals(
            listOf(
                null to null,
                "2026-12-05T10:00:00Z" to "first-comment",
                "2026-12-05T10:00:00Z" to "first-comment"
            ),
            requestedCursors
        )
    }

    @Test
    fun commentSendFailureStaysAnActionErrorAndCanBeSubmittedAgain() {
        var pageLoads = 0
        var sendAttempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoShortVideoCommentsDialog(
                    postId = "short-video-post",
                    onDismiss = {},
                    onCommentAdded = {},
                    loadCommentPageAction = { _, _, _, _ ->
                        pageLoads++
                        Result.success(
                            NexoPostCommentPage(
                                comments = emptyList(),
                                hasMore = false,
                                nextCursorCreatedAt = null,
                                nextCursorCommentId = null
                            )
                        )
                    },
                    addCommentAction = { _, _ ->
                        sendAttempts++
                        if (sendAttempts == 1) {
                            Result.failure(IllegalStateException("Temporary comment send error"))
                        } else {
                            Result.success(Unit)
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Write a comment").performTextInput("A comment to send")
        composeRule.onNodeWithText("Send").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary comment send error").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertDoesNotExist()
        assertEquals(1, pageLoads)

        composeRule.onNodeWithText("Send").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary comment send error").assertDoesNotExist()
        assertEquals(2, sendAttempts)
        assertEquals(1, pageLoads)
    }
}
