package com.nexo.community

import org.junit.Assert.assertEquals
import org.junit.Test

class NexoFriendsSearchTest {

    private fun friend(
        userId: String,
        firstName: String?,
        lastName: String?,
        username: String?,
        city: String? = null,
        hometown: String? = null
    ) = NexoFriendListMember(
        userId = userId,
        memberId = userId.hashCode().toLong(),
        firstName = firstName,
        lastName = lastName,
        username = username,
        city = city,
        hometown = hometown
    )

    @Test
    fun blankQueryReturnsTheLoadedRowsWithoutReordering() {
        val friends = listOf(
            friend("a", "Amina", "Rahman", "amina"),
            friend("b", "Rafi", "Hasan", "rafi")
        )

        assertEquals(friends, filterNexoFriends(friends, "  "))
    }

    @Test
    fun searchMatchesFirstNameLastNameAndCombinedFullNameCaseInsensitively() {
        val friends = listOf(
            friend("a", "Amina", "Rahman", "amina"),
            friend("b", "Rafi", "Hasan", "rafi")
        )

        assertEquals(listOf("a"), filterNexoFriends(friends, "AMINA").map { it.userId })
        assertEquals(listOf("a"), filterNexoFriends(friends, "rahman").map { it.userId })
        assertEquals(listOf("a"), filterNexoFriends(friends, "AMINA RAHMAN").map { it.userId })
    }

    @Test
    fun searchMatchesUsernameCityAndHometown() {
        val friends = listOf(
            friend("a", "Amina", "Rahman", "amina.r", city = "Dhaka"),
            friend("b", "Rafi", "Hasan", "rafi_h", hometown = "Chattogram")
        )

        assertEquals(listOf("a"), filterNexoFriends(friends, "AMINA.R").map { it.userId })
        assertEquals(listOf("a"), filterNexoFriends(friends, "dhaka").map { it.userId })
        assertEquals(listOf("b"), filterNexoFriends(friends, "CHATTOGRAM").map { it.userId })
    }

    @Test
    fun noMatchReturnsAnEmptyList() {
        val friends = listOf(friend("a", "Amina", "Rahman", "amina"))

        assertEquals(emptyList<String>(), filterNexoFriends(friends, "not-found").map { it.userId })
    }
}
