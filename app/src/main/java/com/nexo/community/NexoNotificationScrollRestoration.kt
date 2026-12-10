package com.nexo.community

/** Finds the saved notification anchor after a first-page refresh and bounded page recovery. */
internal fun resolveNexoNotificationScrollIndex(
    notificationIds: List<String>,
    anchorId: String?,
    fallbackIndex: Int
): Int? {
    if (notificationIds.isEmpty()) return null
    val anchorIndex = anchorId?.let(notificationIds::indexOf) ?: -1
    return if (anchorIndex >= 0) {
        anchorIndex
    } else {
        fallbackIndex.coerceIn(0, notificationIds.lastIndex)
    }
}

/** Bounds realtime/tab-return catch-up so a stale anchor cannot trigger unbounded requests. */
internal const val NEXO_NOTIFICATION_SCROLL_RESTORE_MAX_PAGES = 8
