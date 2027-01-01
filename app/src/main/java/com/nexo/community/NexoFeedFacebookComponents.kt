package com.nexo.community

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil.compose.SubcomposeAsyncImage

enum class NexoReactionKind(
    val key: String,
    val label: String,
    val emoji: String,
    val activeColor: Color
) {
    LIKE("like", "Like", "👍", Color(0xFF1877F2)),
    LOVE("love", "Love", "❤️", Color(0xFFF33E58)),
    CARE("care", "Care", "🤗", Color(0xFFF7B125)),
    HAHA("haha", "Haha", "😂", Color(0xFFF7B125)),
    WOW("wow", "Wow", "😮", Color(0xFFF7B125)),
    SAD("sad", "Sad", "😢", Color(0xFFF7B125)),
    ANGRY("angry", "Angry", "😡", Color(0xFFE9710F));

    companion object {
        fun fromKey(raw: String?): NexoReactionKind? {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.key == normalized }
        }
    }
}

enum class NexoCollageMode {
    NONE,
    SINGLE,
    TWO_SIDE_BY_SIDE,
    THREE_HERO_STACK,
    FOUR_GRID
}

data class NexoPhotoCollageLayout(
    val mode: NexoCollageMode,
    val visibleCount: Int,
    val overflowCount: Int
) {
    companion object {
        fun compute(totalPhotos: Int): NexoPhotoCollageLayout {
            val safe = totalPhotos.coerceAtLeast(0)
            return when {
                safe == 0 -> NexoPhotoCollageLayout(NexoCollageMode.NONE, 0, 0)
                safe == 1 -> NexoPhotoCollageLayout(NexoCollageMode.SINGLE, 1, 0)
                safe == 2 -> NexoPhotoCollageLayout(NexoCollageMode.TWO_SIDE_BY_SIDE, 2, 0)
                safe == 3 -> NexoPhotoCollageLayout(NexoCollageMode.THREE_HERO_STACK, 3, 0)
                else -> NexoPhotoCollageLayout(
                    mode = NexoCollageMode.FOUR_GRID,
                    visibleCount = 4,
                    overflowCount = (safe - 4).coerceAtLeast(0)
                )
            }
        }
    }
}

val NexoPostFeelingCatalog: List<String> = listOf(
    "😊 Happy",
    "❤️ Loved",
    "🎉 Celebrating",
    "🙏 Blessed",
    "🤩 Excited",
    "😎 Cool",
    "🤔 Thoughtful",
    "😴 Tired",
    "☕ Drinking coffee",
    "✈️ Traveling",
    "🎧 Listening to music",
    "🍽️ Eating"
)

fun sanitizeNexoFeeling(raw: String?): String? =
    raw?.trim()?.takeIf { it.isNotEmpty() }?.take(80)

fun sanitizeNexoLocation(raw: String?): String? =
    raw?.trim()?.takeIf { it.isNotEmpty() }?.take(120)

fun formatNexoPostMetaLine(feeling: String?, location: String?): String? {
    val cleanFeeling = sanitizeNexoFeeling(feeling)
    val cleanLocation = sanitizeNexoLocation(location)
    return when {
        cleanFeeling != null && cleanLocation != null -> "is feeling $cleanFeeling — at $cleanLocation"
        cleanFeeling != null -> "is feeling $cleanFeeling"
        cleanLocation != null -> "is at $cleanLocation"
        else -> null
    }
}

/**
 * Facebook-style floating pill reaction dock displaying all 7 reactions.
 */
@Composable
fun NexoFloatingReactionDock(
    visible: Boolean,
    selectedReaction: String?,
    onSelect: (String) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return

    val density = LocalDensity.current
    val yOffsetPx = remember(density) { with(density) { (-56).dp.roundToPx() } }
    var animateIn by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateIn = true }

    Popup(
        alignment = Alignment.BottomStart,
        offset = IntOffset(0, yOffsetPx),
        onDismissRequest = onDismiss,
        properties = PopupProperties(
            focusable = true,
            dismissOnBackPress = true,
            dismissOnClickOutside = true
        )
    ) {
        AnimatedVisibility(
            visible = animateIn,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
            modifier = modifier
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                shadowElevation = 10.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    NexoReactionKind.entries.forEach { reaction ->
                        val isSelected = selectedReaction.equals(reaction.key, ignoreCase = true)
                        val scale by animateFloatAsState(
                            targetValue = if (isSelected) 1.25f else 1f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "reaction_scale_${reaction.key}"
                        )
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .scale(scale)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) reaction.activeColor.copy(alpha = 0.18f)
                                    else Color.Transparent
                                )
                                .clickable(
                                    onClickLabel = "React with ${reaction.label}",
                                    role = Role.Button
                                ) {
                                    onSelect(reaction.key)
                                    onDismiss()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(text = reaction.emoji, fontSize = 22.sp)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Facebook-style multi-photo collage grid (1 / 2-split / 3-hero-stack / 4-grid with expandable +N overlay).
 */
@Composable
fun NexoPostPhotoCollage(
    photos: List<NexoPostAttachment>,
    onOpenPhoto: (NexoPostAttachment) -> Unit,
    modifier: Modifier = Modifier
) {
    val layout = remember(photos.size) { NexoPhotoCollageLayout.compute(photos.size) }
    var showAllPhotos by remember(photos) { mutableStateOf(false) }
    val gap = 4.dp

    when (layout.mode) {
        NexoCollageMode.NONE -> Unit
        NexoCollageMode.SINGLE -> {
            NexoCollageTile(
                media = photos[0],
                onClick = { onOpenPhoto(photos[0]) },
                modifier = modifier
                    .fillMaxWidth()
                    .heightIn(min = 200.dp, max = 380.dp)
            )
        }
        NexoCollageMode.TWO_SIDE_BY_SIDE -> {
            Row(
                modifier = modifier.fillMaxWidth().height(230.dp),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                NexoCollageTile(photos[0], { onOpenPhoto(photos[0]) }, Modifier.weight(1f).fillMaxHeight())
                NexoCollageTile(photos[1], { onOpenPhoto(photos[1]) }, Modifier.weight(1f).fillMaxHeight())
            }
        }
        NexoCollageMode.THREE_HERO_STACK -> {
            Row(
                modifier = modifier.fillMaxWidth().height(260.dp),
                horizontalArrangement = Arrangement.spacedBy(gap)
            ) {
                NexoCollageTile(photos[0], { onOpenPhoto(photos[0]) }, Modifier.weight(1.25f).fillMaxHeight())
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(gap)
                ) {
                    NexoCollageTile(photos[1], { onOpenPhoto(photos[1]) }, Modifier.fillMaxWidth().weight(1f))
                    NexoCollageTile(photos[2], { onOpenPhoto(photos[2]) }, Modifier.fillMaxWidth().weight(1f))
                }
            }
        }
        NexoCollageMode.FOUR_GRID -> {
            Column(
                modifier = modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(gap)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(165.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    NexoCollageTile(photos[0], { onOpenPhoto(photos[0]) }, Modifier.weight(1f).fillMaxHeight())
                    NexoCollageTile(photos[1], { onOpenPhoto(photos[1]) }, Modifier.weight(1f).fillMaxHeight())
                }
                Row(
                    modifier = Modifier.fillMaxWidth().height(165.dp),
                    horizontalArrangement = Arrangement.spacedBy(gap)
                ) {
                    NexoCollageTile(photos[2], { onOpenPhoto(photos[2]) }, Modifier.weight(1f).fillMaxHeight())
                    val hasHiddenOverflow = layout.overflowCount > 0 && !showAllPhotos
                    NexoCollageTile(
                        media = photos[3],
                        onClick = {
                            if (hasHiddenOverflow) showAllPhotos = true
                            else onOpenPhoto(photos[3])
                        },
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        overflowCount = if (hasHiddenOverflow) layout.overflowCount else 0
                    )
                }
                if (showAllPhotos && photos.size > 4) {
                    photos.drop(4).chunked(2).forEach { extraRow ->
                        Row(
                            modifier = Modifier.fillMaxWidth().height(165.dp),
                            horizontalArrangement = Arrangement.spacedBy(gap)
                        ) {
                            extraRow.forEach { photo ->
                                NexoCollageTile(
                                    media = photo,
                                    onClick = { onOpenPhoto(photo) },
                                    modifier = Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                            if (extraRow.size == 1) Spacer(Modifier.weight(1f))
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showAllPhotos = false }) {
                            Text("Show fewer photos")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun NexoCollageTile(
    media: NexoPostAttachment,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    overflowCount: Int = 0
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(NexoRadii.small))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable(
                onClickLabel = if (overflowCount > 0) {
                    "Show $overflowCount more photos"
                } else {
                    "Open photo ${media.fileName.takeIf { it.isNotBlank() } ?: "attachment"}"
                },
                role = Role.Button,
                onClick = onClick
            )
    ) {
        SubcomposeAsyncImage(
            model = media.thumbnailSignedUrl ?: media.signedUrl,
            contentDescription = "Photo: ${media.fileName}",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
            loading = {
                NexoMediaLoadingPlaceholder(
                    modifier = Modifier.fillMaxSize(),
                    description = "Loading post photo"
                )
            },
            error = {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        "Unavailable",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        )
        if (overflowCount > 0) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.56f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "+$overflowCount",
                    color = Color.White,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Compact composer chip row for selecting Feeling/Activity and Check-in Location.
 */
@Composable
fun NexoPostComposerMetaRow(
    feeling: String?,
    location: String?,
    enabled: Boolean,
    onFeelingChanged: (String?) -> Unit,
    onLocationChanged: (String?) -> Unit
) {
    var showFeelingDialog by remember { mutableStateOf(false) }
    var showLocationDialog by remember { mutableStateOf(false) }
    var locationDraft by remember { mutableStateOf("") }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AssistChip(
            enabled = enabled,
            onClick = { showFeelingDialog = true },
            leadingIcon = {
                Icon(
                    Icons.Default.SentimentSatisfiedAlt,
                    contentDescription = null,
                    tint = Color(0xFFF7B125),
                    modifier = Modifier.size(18.dp)
                )
            },
            label = {
                Text(
                    text = feeling ?: "Feeling/Activity",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            trailingIcon = if (feeling != null) {
                {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear feeling",
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(enabled = enabled) { onFeelingChanged(null) }
                    )
                }
            } else null
        )

        AssistChip(
            enabled = enabled,
            onClick = {
                locationDraft = location.orEmpty()
                showLocationDialog = true
            },
            leadingIcon = {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = Color(0xFFF33E58),
                    modifier = Modifier.size(18.dp)
                )
            },
            label = {
                Text(
                    text = location ?: "Check in",
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            trailingIcon = if (location != null) {
                {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Clear location",
                        modifier = Modifier
                            .size(16.dp)
                            .clickable(enabled = enabled) { onLocationChanged(null) }
                    )
                }
            } else null
        )
    }

    if (showFeelingDialog) {
        NexoAlertDialog(
            onDismissRequest = { showFeelingDialog = false },
            title = { Text("How are you feeling?") },
            text = {
                Column(
                    modifier = Modifier
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    NexoPostFeelingCatalog.chunked(2).forEach { pair ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            pair.forEach { item ->
                                FilterChip(
                                    selected = feeling == item,
                                    onClick = {
                                        onFeelingChanged(if (feeling == item) null else item)
                                        showFeelingDialog = false
                                    },
                                    label = {
                                        Text(item, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFeelingDialog = false }) { Text("Done") }
            }
        )
    }

    if (showLocationDialog) {
        NexoAlertDialog(
            onDismissRequest = { showLocationDialog = false },
            title = { Text("Check in location") },
            text = {
                OutlinedTextField(
                    value = locationDraft,
                    onValueChange = { locationDraft = it.take(120) },
                    label = { Text("Place or city") },
                    placeholder = { Text("e.g. Dhaka, Bangladesh") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onLocationChanged(sanitizeNexoLocation(locationDraft))
                    showLocationDialog = false
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showLocationDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
