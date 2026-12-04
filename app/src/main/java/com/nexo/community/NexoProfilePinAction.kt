package com.nexo.community

import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable

/**
 * Owner-only profile pin action. Visibility is controlled by the same
 * ownership decision used by the post menu; authorization remains enforced
 * by the server RPC and must never rely on this UI check alone.
 */
@Composable
internal fun NexoProfilePinMenuItem(
    canPinPost: Boolean,
    isPinned: Boolean,
    onToggle: (Boolean) -> Unit
) {
    if (!canPinPost) return

    DropdownMenuItem(
        text = { Text(if (isPinned) "Unpin from profile" else "Pin to profile") },
        onClick = { onToggle(!isPinned) }
    )
}
