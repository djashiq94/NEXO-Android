package com.nexo.community

/**
 * Returns the compact label shown in a navigation unread badge.
 * Negative/zero counts intentionally produce no badge.
 */
internal fun formatNexoUnreadBadgeCount(count: Long): String? = when {
    count <= 0L -> null
    count > 99L -> "99+"
    else -> count.toString()
}
