package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoGroupInviteSearchTest {

    private fun friend(
        userId: String,
        firstName: String?,
        lastName: String?,
        username: String?
    ) = NexoFriendListMember(
        userId = userId,
        memberId = userId.hashCode().toLong(),
        firstName = firstName,
        lastName = lastName,
        username = username
    )

    @Test
    fun emptyQueryReturnsOnlyFriendsNotAlreadyInGroupOrPending() {
        val candidates = listOf(
            friend("friend-1", "Amina", "Rahman", "amina"),
            friend("friend-2", "Rafi", "Hasan", "rafi"),
            friend("member-1", "Current", "Member", "current"),
            friend("pending-1", "Pending", "Invite", "pending")
        )

        val result = filterNexoGroupInviteCandidates(
            friends = candidates,
            memberUserIds = setOf("member-1"),
            pendingInviteUserIds = setOf("pending-1"),
            query = " "
        )

        assertEquals(listOf("friend-1", "friend-2"), result.map { it.userId })
    }

    @Test
    fun queryMatchesFullNameAndUsernameCaseInsensitively() {
        val candidates = listOf(
            friend("friend-1", "Amina", "Rahman", "amina.r"),
            friend("friend-2", "Rafi", "Hasan", "rafi_h"),
            friend("friend-3", "Mina", "Akter", "mina")
        )

        val fullName = filterNexoGroupInviteCandidates(
            friends = candidates,
            memberUserIds = emptySet(),
            pendingInviteUserIds = emptySet(),
            query = "AMINA RAHMAN"
        )
        val username = filterNexoGroupInviteCandidates(
            friends = candidates,
            memberUserIds = emptySet(),
            pendingInviteUserIds = emptySet(),
            query = "RAFI_H"
        )

        assertEquals(listOf("friend-1"), fullName.map { it.userId })
        assertEquals(listOf("friend-2"), username.map { it.userId })
    }

    @Test
    fun queryWithNoMatchReturnsEmptyList() {
        val candidates = listOf(friend("friend-1", "Amina", "Rahman", "amina"))

        val result = filterNexoGroupInviteCandidates(
            friends = candidates,
            memberUserIds = emptySet(),
            pendingInviteUserIds = emptySet(),
            query = "not-a-friend"
        )

        assertEquals(emptyList<String>(), result.map { it.userId })
    }
}
