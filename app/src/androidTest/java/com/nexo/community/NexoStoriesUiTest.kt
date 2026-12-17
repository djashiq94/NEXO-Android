package com.nexo.community

import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlinx.coroutines.CompletableDeferred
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
    fun storyReactionFailureIsAnnouncedAndCanBeRetried() {
        var attempts = 0
        val textStory = videoStory().copy(
            storyType = "text",
            caption = "A text-only story",
            mediaPath = null,
            mimeType = null
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryViewerDialog(
                    stories = listOf(textStory),
                    currentUserId = "viewer-id",
                    onDismiss = {},
                    onMarkViewed = {},
                    onDelete = {},
                    onLoadReactionSummary = { emptyList() },
                    onSetReaction = { _, _ ->
                        attempts++
                        if (attempts == 1) {
                            throw IllegalStateException("Temporary reaction error")
                        }
                        listOf(
                            NexoStoryReactionSummary(
                                reaction = "like",
                                reactionCount = 1,
                                viewerReaction = "like"
                            )
                        )
                    },
                    onLoadReplies = { emptyList() },
                    onSendReply = { _, _ -> "reply-id" }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithContentDescription("Like reaction").performClick()
        composeRule.waitForIdle()

        val error = composeRule.onNodeWithText("Temporary reaction error")
        error.assertIsDisplayed()
        error.assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.LiveRegion,
                LiveRegionMode.Polite
            )
        )

        composeRule.onNodeWithContentDescription("Like reaction").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary reaction error").assertDoesNotExist()
        composeRule.onNodeWithContentDescription("Like reaction, 1 total").assertIsDisplayed()
        assertEquals(2, attempts)
    }

    @Test
    fun storyViewerNavigationAnnouncesPositionAndLabelsFinalCloseAction() {
        var nextCalls = 0
        var dismissCalls = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryViewerNavigation(
                    currentIndex = 1,
                    storyCount = 3,
                    onPrevious = {},
                    onNext = { nextCalls++ },
                    onDismiss = { dismissCalls++ }
                )
            }
        }

        composeRule.onNodeWithContentDescription("Story 2 of 3").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Next story").assertIsDisplayed().performClick()
        assertEquals(1, nextCalls)
        assertEquals(0, dismissCalls)

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryViewerNavigation(
                    currentIndex = 2,
                    storyCount = 3,
                    onPrevious = {},
                    onNext = { nextCalls++ },
                    onDismiss = { dismissCalls++ }
                )
            }
        }

        composeRule.onNodeWithContentDescription("Story 3 of 3").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Close story viewer").assertIsDisplayed().performClick()
        assertEquals(1, nextCalls)
        assertEquals(1, dismissCalls)
    }

    @Test
    fun storyReplySendButtonShowsDisabledAccessibleProgressWhileSending() {
        var sendCount = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryReplySendButton(
                    isSending = true,
                    canSend = true,
                    onSend = { sendCount++ }
                )
            }
        }

        composeRule.onNodeWithContentDescription("Sending private story reply")
            .assertIsDisplayed()
            .assertIsNotEnabled()
        composeRule.onNodeWithText("Send").assertDoesNotExist()
        composeRule.runOnIdle {
            assertEquals(0, sendCount)
        }
    }

    @Test
    fun storyReplySendButtonInvokesCallbackWhenDraftIsReady() {
        var sendCount = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryReplySendButton(
                    isSending = false,
                    canSend = true,
                    onSend = { sendCount++ }
                )
            }
        }

        composeRule.onNodeWithText("Send")
            .assertIsDisplayed()
            .performClick()
        composeRule.runOnIdle {
            assertEquals(1, sendCount)
        }
    }

    @Test
    fun storyReactionExposesNameCountSelectionAndCallback() {
        var selected = true
        var taps = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryReactionButton(
                    label = "Love",
                    emoji = "❤️",
                    count = 4L,
                    selected = selected,
                    onClick = {
                        taps += 1
                        selected = false
                    }
                )
            }
        }

        val reaction = composeRule.onNodeWithContentDescription("Love reaction, 4 total")
        reaction.assertIsDisplayed()
        reaction.assertHasClickAction()
        reaction.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
        )
        reaction.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Selected")
        )
        reaction.performClick()
        composeRule.waitForIdle()

        assertEquals(1, taps)
        reaction.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Not selected")
        )
    }

    @Test
    fun storyReactionCanBeDisabledWhileSaving() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryReactionButton(
                    label = "Like",
                    emoji = "👍",
                    count = 0L,
                    selected = false,
                    enabled = false,
                    onClick = {}
                )
            }
        }

        composeRule.onNodeWithContentDescription("Like reaction")
            .assertIsDisplayed()
            .assertIsNotEnabled()
    }

    @Test
    fun storyMediaFailureCanBeRetried() {
        var attempts = 0
        var viewTrackingAttempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryViewerDialog(
                    stories = listOf(videoStory()),
                    currentUserId = "viewer-id",
                    onDismiss = {},
                    onMarkViewed = { viewTrackingAttempts += 1 },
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
        assertEquals("Media retry must not repeat view tracking", 1, viewTrackingAttempts)
    }

    @Test
    fun sharedPostStoryShowsReferenceAndOpensOriginalPost() {
        var openedPostId: String? = null
        val story = NexoStoryRow(
            storyId = "shared-story-id",
            userId = "story-owner-id",
            firstName = "Story",
            lastName = "Owner",
            username = "storyowner",
            storyType = "post_share",
            caption = "A short note from the story owner",
            mediaPath = null,
            mimeType = null,
            visibility = "public",
            createdAt = "2026-12-05T10:00:00Z",
            expiresAt = "2026-12-06T10:00:00Z",
            viewedByMe = false,
            viewCount = 0L,
            sharedPostId = "original-post-id",
            sharedPostAuthorName = "Original Author",
            sharedPostContent = "Original post text",
            sharedPostVisibility = "friends"
        )

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryViewerDialog(
                    stories = listOf(story),
                    currentUserId = "viewer-id",
                    onDismiss = {},
                    onMarkViewed = {},
                    onDelete = {},
                    onOpenSharedPost = { openedPostId = it }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Shared a post").assertIsDisplayed()
        composeRule.onNodeWithText("Original post text").assertIsDisplayed()
        composeRule.onNodeWithText("Open original post").performClick()
        assertEquals("original-post-id", openedPostId)
    }

    @Test
    fun delayedViewTrackingDoesNotBlockStoryMediaLoading() {
        val viewTrackingGate = CompletableDeferred<Unit>()
        var mediaLoadAttempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryViewerDialog(
                    stories = listOf(videoStory()),
                    currentUserId = "viewer-id",
                    onDismiss = {},
                    onMarkViewed = { viewTrackingGate.await() },
                    onDelete = {},
                    onLoadMedia = {
                        mediaLoadAttempts += 1
                        "https://example.com/video.mp4"
                    }
                )
            }
        }

        // The tracking operation remains suspended, but media should still load.
        composeRule.waitUntil(timeoutMillis = 5_000) { mediaLoadAttempts == 1 }
        composeRule.onNodeWithText("Play video").assertIsDisplayed()

        viewTrackingGate.complete(Unit)
        composeRule.waitForIdle()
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
        composeRule.onNodeWithText("This story view could not be recorded.")
            .assertIsDisplayed()
            .assert(
                SemanticsMatcher.expectValue(
                    SemanticsProperties.LiveRegion,
                    LiveRegionMode.Polite
                )
            )
    }

    @Test
    fun storyStripCreateAndMemberTilesExposeAccessibleClickActions() {
        var createRequested = false
        var openedStory = false

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoriesStrip(
                    stories = listOf(videoStory()),
                    currentUserId = "viewer-id",
                    loading = false,
                    onCreateStory = { createRequested = true },
                    onOpenStories = { openedStory = true }
                )
            }
        }

        composeRule.onNodeWithText("Create story")
            .assertIsDisplayed()
            .assertHasClickAction()
            .performClick()
        assertEquals(true, createRequested)

        composeRule.onNodeWithText("Story Author")
            .assertIsDisplayed()
            .assertHasClickAction()
            .performClick()
        assertEquals(true, openedStory)
    }


    @Test
    fun ownerViewerListInitialLoadErrorCanBeRetried() {
        var attempts = 0
        val story = videoStory().copy(userId = "author-id", viewCount = 3L)

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryViewerDialog(
                    stories = listOf(story),
                    currentUserId = "author-id",
                    onDismiss = {},
                    onMarkViewed = {},
                    onDelete = {},
                    onLoadMedia = { "https://example.com/video.mp4" },
                    onLoadViewers = { _, _, _ ->
                        attempts += 1
                        if (attempts == 1) {
                            throw IllegalStateException("Temporary story viewer error")
                        }
                        emptyList()
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("3 views").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary story viewer error").assertIsDisplayed()
        composeRule.onNodeWithText("No views yet").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("No views yet").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary story viewer error").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test
    fun nonOwnerCannotSeeStoryViewerCountAction() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryViewerDialog(
                    stories = listOf(videoStory().copy(viewCount = 3L)),
                    currentUserId = "another-member-id",
                    onDismiss = {},
                    onMarkViewed = {},
                    onDelete = {},
                    onLoadMedia = { "https://example.com/video.mp4" }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("3 views").assertDoesNotExist()
    }

    @Test
    fun viewerPaginationFailureKeepsLoadedRowsAndRetriesNextPage() {
        var attempts = 0
        val firstPage = (0 until 30).map { index ->
            NexoStoryViewer(
                viewerId = "viewer-$index",
                viewerName = "Viewer $index",
                viewedAt = "2026-12-06T08:00:00Z"
            )
        }

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NexoStoryViewerDialog(
                    stories = listOf(videoStory().copy(userId = "author-id", viewCount = 31L)),
                    currentUserId = "author-id",
                    onDismiss = {},
                    onMarkViewed = {},
                    onDelete = {},
                    onLoadMedia = { "https://example.com/video.mp4" },
                    onLoadViewers = { _, _, offset ->
                        attempts += 1
                        when (attempts) {
                            1 -> firstPage
                            2 -> throw IllegalStateException("Temporary next viewer page error")
                            else -> listOf(
                                NexoStoryViewer(
                                    viewerId = "viewer-30",
                                    viewerName = "Viewer 30",
                                    viewedAt = "2026-12-06T08:01:00Z"
                                )
                            )
                        }
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("31 views").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Viewer 0").assertExists()

        composeRule.onNodeWithText("Load more").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary next viewer page error").assertExists()
        composeRule.onNodeWithText("Viewer 0").assertExists()

        composeRule.onNodeWithText("Try again").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary next viewer page error").assertDoesNotExist()
        composeRule.onNodeWithText("Viewer 30").assertExists()
        assertEquals(3, attempts)
    }
}
