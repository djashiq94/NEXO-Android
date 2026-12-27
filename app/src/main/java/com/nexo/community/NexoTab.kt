package com.nexo.community

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder

internal enum class NexoTab(val label: String) {
    Home("Home"),
    Videos("Reels"),
    Discover("Discover"),
    Friends("Friends"),
    Messages("Chats"),
    Groups("Communities"),
    Channels("Channels"),
    Marketplace("Marketplace"),
    Notifications("Notifications"),
    Profile("Profile"),
    Settings("Settings")
}

/** Five phone-first destinations: Home, Reels, Communities, Messages and Profile. */
internal val NexoPhonePrimaryDestinations = listOf(
    NexoTab.Home,
    NexoTab.Videos,
    NexoTab.Groups,
    NexoTab.Messages,
    NexoTab.Profile
)

/** Secondary destinations kept in the navigation drawer. */
internal val NexoDrawerSecondaryDestinations = listOf(
    NexoTab.Discover,
    NexoTab.Friends,
    NexoTab.Channels,
    NexoTab.Marketplace,
    NexoTab.Notifications,
    NexoTab.Settings
)

internal val NexoDrawerDestinations = listOf(
    NexoTab.Discover,
    NexoTab.Friends,
    NexoTab.Channels,
    NexoTab.Marketplace,
    NexoTab.Profile,
    NexoTab.Messages,
    NexoTab.Notifications,
    NexoTab.Settings
)

@Composable
internal fun rememberNexoSelectedTab(): MutableState<NexoTab> =
    rememberSaveable { mutableStateOf(NexoTab.Home) }

@Composable
internal fun NexoTabStateHost(
    selectedTab: NexoTab,
    content: @Composable () -> Unit
) {
    val stateHolder = rememberSaveableStateHolder()
    stateHolder.SaveableStateProvider(selectedTab.name) {
        key(selectedTab) {
            content()
        }
    }
}


/**
 * Retains each root tab's saveable Compose state while another tab is displayed.
 * The account key isolates restored tab state between authenticated accounts.
 */
@Composable
internal fun NexoAccountTabContent(
    accountId: String?,
    tab: NexoTab,
    content: @Composable () -> Unit
) {
    key(accountId) {
        val stateHolder = rememberSaveableStateHolder()
        stateHolder.SaveableStateProvider(key = tab.name) {
            content()
        }
    }
}
