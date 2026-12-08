package com.nexo.community

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoNotificationsUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    private fun notification(
        id: String,
        title: String,
        readAt: String? = null
    ) = NexoNotificationItem(
        id = id,
        notificationType = "friend_request",
        category = "social",
        title = title,
        body = "sent you a friend request",
        createdAt = "2026-12-05T10:00:00Z",
        lastEventAt = "2026-12-05T10:00:00Z",
        readAt = readAt
    )

    @Test
    fun notificationRowAnnouncesReadStateToAccessibility() {
        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NotificationsScreen(
                    onOpenNotification = {},
                    currentUserId = "test-user",
                    enableRealtime = false,
                    loadNotificationsPage = { _, _, _, _ ->
                        NexoNotificationResult(
                            success = true,
                            data = listOf(
                                notification("unread-1", "Unread update"),
                                notification("read-1", "Read update", readAt = "2026-12-05T11:00:00Z")
                            )
                        )
                    },
                    loadUnreadCountPage = {
                        NexoNotificationResult(success = true, data = 1L)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Unread update").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Unread notification")
        )
        composeRule.onNodeWithText("Read update").assert(
            SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, "Read notification")
        )
    }

    @Test
    fun initialNotificationLoadFailureCanBeRetried() {
        var attempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NotificationsScreen(
                    onOpenNotification = {},
                    currentUserId = "test-user",
                    enableRealtime = false,
                    loadNotificationsPage = { _, _, _, _ ->
                        attempts++
                        if (attempts == 1) {
                            NexoNotificationResult(
                                success = false,
                                error = "Temporary notifications load error"
                            )
                        } else {
                            NexoNotificationResult(
                                success = true,
                                data = listOf(notification("notification-1", "Friend request"))
                            )
                        }
                    },
                    loadUnreadCountPage = {
                        NexoNotificationResult(success = true, data = 1L)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Temporary notifications load error").assertIsDisplayed()
        composeRule.onNodeWithText("You're all caught up").assertDoesNotExist()

        composeRule.onNodeWithText("Try again").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Friend request").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary notifications load error").assertDoesNotExist()
        assertEquals(2, attempts)
    }

    @Test
    fun notificationPaginationFailureShowsItsOwnRetryAndPreservesRows() {
        var loadCount = 0
        val firstPage = (1..30).map { index ->
            notification("notification-$index", "Notification $index")
        }

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NotificationsScreen(
                    onOpenNotification = {},
                    currentUserId = "test-user",
                    enableRealtime = false,
                    loadNotificationsPage = { _, _, offset, _ ->
                        loadCount++
                        when (offset) {
                            0 -> NexoNotificationResult(success = true, data = firstPage)
                            30 -> if (loadCount == 2) {
                                NexoNotificationResult(
                                    success = false,
                                    error = "Temporary older notifications error"
                                )
                            } else {
                                NexoNotificationResult(
                                    success = true,
                                    data = listOf(notification("notification-31", "Notification 31"))
                                )
                            }
                            else -> NexoNotificationResult(success = true, data = emptyList())
                        }
                    },
                    loadUnreadCountPage = {
                        NexoNotificationResult(success = true, data = 0L)
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Notification 1").assertIsDisplayed()
        composeRule.onNodeWithText("Load older notifications")
            .performScrollTo()
            .performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary older notifications error").performScrollTo()
        composeRule.onNodeWithText("Temporary older notifications error").assertIsDisplayed()
        composeRule.onNodeWithText("Notification 1").assertExists()

        composeRule.onNodeWithText("Try again").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Notification 31").assertIsDisplayed()
        composeRule.onNodeWithText("Temporary older notifications error").assertDoesNotExist()
        assertEquals(3, loadCount)
    }

    @Test
    fun markAllReadFailureIsVisibleWithoutClearingNotificationRows() {
        var markAllReadAttempts = 0

        composeRule.setContent {
            NexoTheme(darkMode = false) {
                NotificationsScreen(
                    onOpenNotification = {},
                    currentUserId = "test-user",
                    enableRealtime = false,
                    loadNotificationsPage = { _, _, _, _ ->
                        NexoNotificationResult(
                            success = true,
                            data = listOf(notification("notification-1", "Unread update"))
                        )
                    },
                    loadUnreadCountPage = {
                        NexoNotificationResult(success = true, data = 2L)
                    },
                    markAllReadPage = {
                        markAllReadAttempts++
                        NexoNotificationResult(
                            success = false,
                            error = "Temporary mark-all-read error"
                        )
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("Mark all read").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Temporary mark-all-read error").assertIsDisplayed()
        composeRule.onNodeWithText("Unread update").assertIsDisplayed()
        assertEquals(1, markAllReadAttempts)
    }
}
