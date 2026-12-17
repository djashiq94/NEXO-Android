package com.nexo.community

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoChatTransientStateUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun transientChatUiStateResetsWhenConversationChanges() {
        var conversationId by mutableStateOf("conversation-a")
        var conversationAState: NexoChatTransientUiState? = null
        var conversationBState: NexoChatTransientUiState? = null

        composeRule.setContent {
            val state = rememberNexoChatTransientUiState(conversationId)
            SideEffect {
                when (conversationId) {
                    "conversation-a" -> conversationAState = state
                    "conversation-b" -> conversationBState = state
                }
            }
        }

        composeRule.runOnIdle {
            val firstState = checkNotNull(conversationAState)
            firstState.isLoading.value = false
            firstState.isUploadingAttachment.value = true
            firstState.isSending.value = true
            firstState.errorMessage.value = "Previous conversation error"

            conversationId = "conversation-b"
        }
        composeRule.waitForIdle()

        val firstState = checkNotNull(conversationAState)
        val secondState = checkNotNull(conversationBState)
        assertNotSame(firstState, secondState)

        assertTrue(secondState.isLoading.value)
        assertFalse(secondState.isUploadingAttachment.value)
        assertFalse(secondState.isSending.value)
        assertNull(secondState.errorMessage.value)
    }
}
