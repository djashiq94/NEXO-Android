package com.nexo.community

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties


data class NexoCommentReactionOption(
    val id: String,
    val label: String,
    val emoji: String
)

object NexoCommentReactions {
    val options = listOf(
        NexoCommentReactionOption("like", "Like", "👍"),
        NexoCommentReactionOption("love", "Love", "❤️"),
        NexoCommentReactionOption("care", "Care", "🤗"),
        NexoCommentReactionOption("haha", "Haha", "😂"),
        NexoCommentReactionOption("wow", "Wow", "😮"),
        NexoCommentReactionOption("sad", "Sad", "😢"),
        NexoCommentReactionOption("angry", "Angry", "😡")
    )

    val ids: Set<String> = options.map(NexoCommentReactionOption::id).toSet()

    fun find(id: String?): NexoCommentReactionOption? =
        id?.let { selected -> options.firstOrNull { it.id == selected } }
}

@Composable
fun NexoReactionPicker(
    visible: Boolean,
    selectedReaction: String?,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
    anchorOffset: IntOffset? = null
) {
    if (!visible) return

    Popup(
        alignment = Alignment.TopStart,
        offset = anchorOffset ?: IntOffset.Zero,
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        val showAllReactions = androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(false) }
        val quickReactionIds = listOf("love", "haha", "wow", "sad", "angry", "like")
        val visibleOptions = if (showAllReactions.value) NexoCommentReactions.options
            else quickReactionIds.mapNotNull { NexoCommentReactions.find(it) }

        AnimatedVisibility(
            visible = visible,
            modifier = modifier,
            enter = fadeIn(tween(120)) + scaleIn(
                initialScale = 0.55f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            ),
            exit = fadeOut(tween(90)) + scaleOut(targetScale = 0.65f)
        ) {
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                shadowElevation = 14.dp,
                tonalElevation = 4.dp,
                modifier = Modifier.border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    RoundedCornerShape(28.dp)
                )
            ) {
                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .widthIn(max = 360.dp)
                        .padding(horizontal = 7.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    visibleOptions.forEachIndexed { index, option ->
                        AnimatedVisibility(
                            visible = visible,
                            enter = fadeIn(
                                animationSpec = tween(
                                    durationMillis = 120,
                                    delayMillis = index * 45
                                )
                            ) + scaleIn(
                                initialScale = 0.25f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                )
                            ),
                            exit = fadeOut(tween(70)) + scaleOut(targetScale = 0.5f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (selectedReaction == option.id) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            Color.Transparent
                                        }
                                    )
                                    .clickable {
                                        onSelect(option.id)
                                        onDismiss()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = option.emoji,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                            }
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                             .clickable { showAllReactions.value = !showAllReactions.value },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (showAllReactions.value) "×" else "+",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}
