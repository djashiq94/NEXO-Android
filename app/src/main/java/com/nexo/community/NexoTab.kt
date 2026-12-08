package com.nexo.community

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
