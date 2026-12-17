package com.nexo.community

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class NexoOtherUserProfileStateUiTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun transientActionStateResetsWhenViewedMemberChanges() {
        var viewedUserId by mutableStateOf("member-a")
        var memberAState: NexoOtherMemberProfileTransientState? = null
        var memberBState: NexoOtherMemberProfileTransientState? = null

        composeRule.setContent {
            val state = rememberNexoOtherMemberProfileTransientState(viewedUserId)
            SideEffect {
                when (viewedUserId) {
                    "member-a" -> memberAState = state
                    "member-b" -> memberBState = state
                }
            }
        }

        composeRule.runOnIdle {
            val firstState = memberAState
            assertNotNull(firstState)

            firstState!!.isActionLoading.value = true
            firstState.isMessagingLoading.value = true
            firstState.errorMessage.value = "Previous member error"
            firstState.successMessage.value = "Previous member success"
            firstState.incomingRequestId.value = "incoming-a"
            firstState.outgoingRequestId.value = "outgoing-a"
            firstState.showUnfriendDialog.value = true
            firstState.showBlockDialog.value = true

            viewedUserId = "member-b"
        }
        composeRule.waitForIdle()

        val firstState = memberAState
        val secondState = memberBState
        assertNotNull(firstState)
        assertNotNull(secondState)
        assertNotSame(firstState, secondState)

        secondState!!.let { state ->
            assertFalse(state.isActionLoading.value)
            assertFalse(state.isMessagingLoading.value)
            assertNull(state.errorMessage.value)
            assertNull(state.successMessage.value)
            assertNull(state.incomingRequestId.value)
            assertNull(state.outgoingRequestId.value)
            assertFalse(state.showUnfriendDialog.value)
            assertFalse(state.showBlockDialog.value)
        }
    }
}
