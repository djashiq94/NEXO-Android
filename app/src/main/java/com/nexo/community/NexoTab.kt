package com.nexo.community

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable

/**
 * App destinations used by the authenticated root navigation.
 *
 * Enum values are saveable by Compose, allowing the selected root destination
 * to survive configuration changes and system process recreation.
 */
internal enum class NexoTab(val label: String) {
    Home("Home"),
    Videos("Reels"),
    Discover("Discover"),
    Friends("Friends"),
    Messages("Messages"),
    Groups("Groups"),
    Channels("Channels"),
    Notifications("Alerts"),
    Profile("Profile"),
    Settings("Settings")
}

/** The five destinations reserved for phone bottom navigation and the wide navigation rail. */
internal val NexoPhonePrimaryDestinations = listOf(
    NexoTab.Home,
    NexoTab.Friends,
    NexoTab.Videos,
    NexoTab.Groups,
    NexoTab.Profile
)

/** Secondary destinations kept in the navigation drawer rather than the primary bar. */
internal val NexoDrawerSecondaryDestinations = listOf(
    NexoTab.Discover,
    NexoTab.Channels,
    NexoTab.Messages,
    NexoTab.Notifications,
    NexoTab.Settings
)

/** Full drawer route set, including Profile which is also a primary destination. */
internal val NexoDrawerDestinations = listOf(
    NexoTab.Discover,
    NexoTab.Channels,
    NexoTab.Profile,
    NexoTab.Messages,
    NexoTab.Notifications,
    NexoTab.Settings
)

/** Saveable holder shared by the authenticated app shell and navigation restoration tests. */
@Composable
internal fun rememberNexoSelectedTab(): MutableState<NexoTab> =
    rememberSaveable { mutableStateOf(NexoTab.Home) }
