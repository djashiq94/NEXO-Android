package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.selection.selectable
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.material3.Shapes
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.size
import androidx.compose.material3.IconButton
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil.compose.SubcomposeAsyncImage

/**
 * Keeps reading surfaces centered and bounded on wide tablets/foldables while
 * remaining full-width on phones. The outer modifier retains the available
 * width; the child is measured at the smaller content width.
 */
fun Modifier.nexoResponsiveWidth(maxWidth: Dp = 1200.dp): Modifier = this.then(
    Modifier.layout { measurable, constraints ->
        if (!constraints.hasBoundedWidth) {
            val placeable = measurable.measure(constraints)
            layout(placeable.width, placeable.height) {
                placeable.placeRelative(0, 0)
            }
        } else {
            val contentWidth = minOf(
                constraints.maxWidth,
                maxWidth.roundToPx()
            ).coerceAtLeast(constraints.minWidth)
            val placeable = measurable.measure(
                constraints.copy(
                    minWidth = contentWidth,
                    maxWidth = contentWidth
                )
            )
            layout(constraints.maxWidth, placeable.height) {
                placeable.placeRelative(
                    x = (constraints.maxWidth - placeable.width) / 2,
                    y = 0
                )
            }
        }
    }
)

/** Shared visual tokens for the NEXO social and messaging experience. */
object NexoColors {
    val BrandBlue = Color(0xFF0866FF)
    val BrandBlueDark = Color(0xFF4599FF)
    val Purple = Color(0xFF7652D6)
    val Teal = Color(0xFF16A6A1)
    // Darker teal is reserved for white-label actions; the bright brand teal
    // remains available for gradients and decorative accents.
    val TealAction = Color(0xFF0D7773)
    val ChatOutgoingText = Color.White
    val ChatReadReceipt = Color(0xFFDAFFFA)
    val ChatOutgoingDefault = Color(0xFF356AE6)
    val ChatOutgoingOcean = Color(0xFF176B87)
    val ChatOutgoingForest = Color(0xFF2F6B4F)
    val ChatOutgoingSunset = Color(0xFFAD4B2E)
    val ChatOutgoingLavender = Purple
    val ChatOutgoingMidnight = Color(0xFF24324A)
    val LightCanvas = Color(0xFFF0F2F5)
    val LightSurface = Color.White
    val LightText = Color(0xFF1C1E21)
    val SecondaryText = Color(0xFF65676B)
    val DarkCanvas = Color(0xFF18191A)
    val DarkSurface = Color(0xFF242526)
    val DarkSurfaceVariant = Color(0xFF3A3B3C)
    val DarkText = Color(0xFFE4E6EB)
    val DarkSecondaryText = Color(0xFFB0B3B8)
}

object NexoSpacing {
    val xxs = 4.dp
    val xs = 8.dp
    val sm = 12.dp
    val md = 16.dp
    val lg = 20.dp
    val xl = 24.dp
    val xxl = 32.dp
}

object NexoRadii {
    val small = 8.dp
    val medium = 12.dp
    val large = 16.dp
    val extraLarge = 20.dp
}

@Composable
fun NexoTheme(
    darkMode: Boolean,
    content: @Composable () -> Unit
) {
    val scheme = if (darkMode) {
        darkColorScheme(
            primary = NexoColors.BrandBlueDark,
            secondary = NexoColors.DarkSecondaryText,
            tertiary = Color(0xFF57C7C2),
            background = NexoColors.DarkCanvas,
            surface = NexoColors.DarkSurface,
            surfaceVariant = NexoColors.DarkSurfaceVariant,
            onBackground = NexoColors.DarkText,
            onSurface = NexoColors.DarkText,
            onSurfaceVariant = NexoColors.DarkSecondaryText
        )
    } else {
        lightColorScheme(
            primary = NexoColors.BrandBlue,
            secondary = NexoColors.SecondaryText,
            tertiary = NexoColors.Teal,
            background = NexoColors.LightCanvas,
            surface = NexoColors.LightSurface,
            surfaceVariant = Color(0xFFE4E6EB),
            onBackground = NexoColors.LightText,
            onSurface = NexoColors.LightText,
            onSurfaceVariant = NexoColors.SecondaryText
        )
    }

    val shapes = Shapes(
        extraSmall = RoundedCornerShape(4.dp),
        small = RoundedCornerShape(NexoRadii.small),
        medium = RoundedCornerShape(NexoRadii.medium),
        large = RoundedCornerShape(NexoRadii.large),
        extraLarge = RoundedCornerShape(NexoRadii.extraLarge)
    )

    MaterialTheme(
        colorScheme = scheme,
        shapes = shapes,
        typography = NexoTypography,
        content = content
    )
}


/** Shared full-width loading state for screens and content sections. */
@Composable
fun NexoLoadingState(
    message: String = "Loading…",
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth().padding(NexoSpacing.xl), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator(
                modifier = Modifier.semantics {
                    contentDescription = message
                    progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
                }
            )
            Spacer(Modifier.height(NexoSpacing.sm))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * Compact accessible progress indicator for in-place actions (follow, accept,
 * save, send). The description is announced as an indeterminate progress task.
 */
@Composable
fun NexoInlineProgressIndicator(
    description: String,
    modifier: Modifier = Modifier,
    size: Dp = 18.dp
) {
    CircularProgressIndicator(
        modifier = modifier
            .size(size)
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
        strokeWidth = 2.dp
    )
}

/**
 * Shared full-width progress bar for non-blocking work inside an already-visible
 * surface, such as media hydration, preference saves and background refreshes.
 */
@Composable
fun NexoLinearProgressIndicator(
    description: String,
    modifier: Modifier = Modifier
) {
    LinearProgressIndicator(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            }
    )
}

/** Shared retryable error state. Errors remain visible and never masquerade as empty data. */
@Composable
fun NexoErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxWidth().padding(NexoSpacing.md),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            message,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = MaterialTheme.colorScheme.error,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(NexoSpacing.xs))
        NexoOutlinedActionButton(text = "Try again", onClick = onRetry)
    }
}

/** Shared empty state with an optional semantic icon. */
@Composable
fun NexoEmptyState(
    title: String,
    message: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier,
    iconSize: Dp = 24.dp,
    titleStyle: TextStyle? = null,
    expandToFill: Boolean = true,
    titleWeight: FontWeight = FontWeight.Bold
) {
    val stateModifier = if (expandToFill) Modifier.fillMaxSize() else Modifier.fillMaxWidth()
    Column(
        modifier = modifier.then(stateModifier).padding(NexoSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(
                icon,
                contentDescription = null,
                modifier = Modifier.size(iconSize),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(NexoSpacing.sm))
        }
        Text(
            title,
            modifier = Modifier.semantics { heading() },
            style = titleStyle ?: MaterialTheme.typography.titleMedium,
            fontWeight = titleWeight,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(NexoSpacing.xs))
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/**
 * Static skeleton block for content placeholders while authenticated data is loading.
 * The caller controls size so list, feed and profile layouts can share one treatment.
 */
@Composable
fun NexoSkeletonBlock(
    modifier: Modifier = Modifier,
    height: Dp = 14.dp,
    shape: Shape = RoundedCornerShape(NexoRadii.small),
    color: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    Box(
        modifier = modifier
            .height(height)
            .clip(shape)
            .background(color)
    )
}

/** Accessible row skeleton for a member, inbox or notification list item. */
@Composable
fun NexoListRowSkeleton(
    modifier: Modifier = Modifier,
    description: String = "Loading list item",
    avatarSize: Dp = 44.dp
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NexoSpacing.md, vertical = NexoSpacing.sm)
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
    ) {
        NexoSkeletonBlock(
            modifier = Modifier.size(avatarSize),
            height = avatarSize,
            shape = CircleShape
        )
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
        ) {
            NexoSkeletonBlock(
                modifier = Modifier.fillMaxWidth(.52f),
                height = 14.dp
            )
            NexoSkeletonBlock(
                modifier = Modifier.fillMaxWidth(.88f),
                height = 10.dp
            )
        }
    }
}

/** Feed-card skeleton matching the shared post layout without placeholder content. */
@Composable
fun NexoPostCardSkeleton(
    modifier: Modifier = Modifier,
    description: String = "Loading post",
    showMedia: Boolean = true
) {
    NexoSurfaceCard(
        modifier = modifier
            .fillMaxWidth()
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            }
    ) {
        Column(
            modifier = Modifier.fillMaxWidth().padding(NexoSpacing.md),
            verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
            ) {
                NexoSkeletonBlock(
                    modifier = Modifier.size(44.dp),
                    height = 44.dp,
                    shape = CircleShape
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)
                ) {
                    NexoSkeletonBlock(Modifier.fillMaxWidth(.48f), height = 14.dp)
                    NexoSkeletonBlock(Modifier.fillMaxWidth(.3f), height = 10.dp)
                }
                NexoSkeletonBlock(Modifier.size(20.dp), height = 20.dp, shape = CircleShape)
            }
            NexoSkeletonBlock(Modifier.fillMaxWidth(), height = 14.dp)
            NexoSkeletonBlock(Modifier.fillMaxWidth(.76f), height = 14.dp)
            if (showMedia) {
                NexoSkeletonBlock(
                    modifier = Modifier.fillMaxWidth(),
                    height = 176.dp,
                    shape = MaterialTheme.shapes.medium
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
            ) {
                repeat(3) {
                    NexoSkeletonBlock(
                        modifier = Modifier.weight(1f),
                        height = 28.dp
                    )
                }
            }
        }
    }
}

/** Accessible placeholder used by image/video surfaces before media is ready. */
@Composable
fun NexoMediaLoadingPlaceholder(
    modifier: Modifier = Modifier,
    description: String = "Loading media",
    shape: Shape = MaterialTheme.shapes.medium,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant,
    indicatorColor: Color = MaterialTheme.colorScheme.primary,
    message: String? = null,
    messageColor: Color = MaterialTheme.colorScheme.onSurfaceVariant
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .semantics {
                contentDescription = description
                progressBarRangeInfo = ProgressBarRangeInfo.Indeterminate
            },
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(NexoSpacing.sm)
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = indicatorColor,
                strokeWidth = 2.dp
            )
            if (!message.isNullOrBlank()) {
                Text(
                    text = message,
                    color = messageColor,
                    style = MaterialTheme.typography.bodySmall,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/** Shared dialog surface for NEXO flows that need custom content and actions. */
@Composable
fun NexoAlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = MaterialTheme.shapes.large
) {
    AlertDialog(
        onDismissRequest = onDismissRequest,
        confirmButton = confirmButton,
        modifier = modifier,
        dismissButton = dismissButton,
        icon = icon,
        title = title?.let { titleContent ->
            {
                Box(
                    modifier = Modifier.semantics(mergeDescendants = true) {
                        heading()
                    }
                ) {
                    titleContent()
                }
            }
        },
        text = text,
        shape = shape
    )
}

/** Consistent confirmation dialog for destructive and non-destructive actions. */
@Composable
fun NexoConfirmationDialog(
    visible: Boolean,
    onDismiss: () -> Unit,
    title: String,
    message: String,
    onConfirm: () -> Unit,
    confirmLabel: String = "Confirm",
    dismissLabel: String = "Cancel",
    destructive: Boolean = false,
    loading: Boolean = false,
    errorMessage: String? = null
) {
    if (!visible) return
    val containerColor = if (destructive) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.primary
    }
    val contentColor = if (destructive) {
        MaterialTheme.colorScheme.onError
    } else {
        MaterialTheme.colorScheme.onPrimary
    }
    NexoAlertDialog(
        onDismissRequest = { if (!loading) onDismiss() },
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
                Text(message)
                errorMessage?.takeIf { it.isNotBlank() }?.let { error ->
                    Text(
                        text = error,
                        modifier = Modifier.semantics {
                            liveRegion = LiveRegionMode.Polite
                        },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            NexoPrimaryButton(
                text = confirmLabel,
                onClick = onConfirm,
                loading = loading,
                containerColor = containerColor,
                contentColor = contentColor
            )
        },
        dismissButton = {
            NexoTextButton(
                onClick = onDismiss,
                enabled = !loading
            ) {
                Text(dismissLabel)
            }
        }
    )
}

/** Inline action error that is announced politely when it appears. */
@Composable
fun NexoInlineError(
    message: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.error,
    textAlign: TextAlign = TextAlign.Start
) {
    if (message.isBlank()) return
    Text(
        text = message,
        modifier = modifier.semantics {
            liveRegion = LiveRegionMode.Polite
        },
        color = color,
        style = MaterialTheme.typography.bodySmall,
        textAlign = textAlign
    )
}

/** Shared app-shell Snackbar styling and placement. */
@Composable
fun NexoSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier
) {
    SnackbarHost(
        hostState = hostState,
        modifier = modifier
    ) { data ->
        Snackbar(
            snackbarData = data,
            modifier = Modifier.semantics {
                liveRegion = LiveRegionMode.Polite
            },
            containerColor = MaterialTheme.colorScheme.inverseSurface,
            contentColor = MaterialTheme.colorScheme.inverseOnSurface,
            actionColor = MaterialTheme.colorScheme.inversePrimary
        )
    }
}

/** Shared card treatment for section-level content across social screens. */
@Composable
fun NexoSurfaceCard(
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.large,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    elevation: Dp = NexoElevation.card,
    border: BorderStroke? = null,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = shape,
        border = border,
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = elevation),
        content = content
    )
}

/**
 * Responsive two-pane surface. On compact screens, the secondary content is
 * stacked first to preserve the existing profile reading order; on wide
 * screens it becomes a side panel beside the primary content.
 */
@Composable
fun NexoAdaptiveTwoPane(
    modifier: Modifier = Modifier,
    breakpoint: Dp = 840.dp,
    primaryWeight: Float = 1.65f,
    secondaryWeight: Float = 1f,
    primary: @Composable () -> Unit,
    secondary: @Composable () -> Unit
) {
    val foldLayout = LocalNexoFoldLayoutInfo.current
    val paneGap = resolveNexoTwoPaneGap(NexoSpacing.lg, foldLayout)

    BoxWithConstraints(modifier = modifier.fillMaxWidth()) {
        if (shouldUseNexoTwoPane(maxWidth, breakpoint, foldLayout)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(paneGap),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(primaryWeight)) {
                    primary()
                }
                Column(modifier = Modifier.weight(secondaryWeight)) {
                    secondary()
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxWidth()) {
                secondary()
                Spacer(Modifier.height(NexoSpacing.md))
                primary()
            }
        }
    }
}

/** Page-level title text with consistent TalkBack heading semantics. */
@Composable
fun NexoHeadingText(
    text: String,
    modifier: Modifier = Modifier,
    style: TextStyle = MaterialTheme.typography.headlineSmall,
    fontWeight: FontWeight? = null,
    color: Color = MaterialTheme.colorScheme.onSurface,
    maxLines: Int = Int.MAX_VALUE
) {
    Text(
        text = text,
        modifier = modifier.semantics { heading() },
        style = style,
        fontWeight = fontWeight,
        color = color,
        maxLines = maxLines
    )
}

/** Consistent section heading with an optional contextual action. */
@Composable
fun NexoSectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    actionEnabled: Boolean = true,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = NexoSpacing.md, vertical = NexoSpacing.sm),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                title,
                modifier = Modifier.semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            NexoTextActionButton(
                text = actionLabel,
                onClick = onAction,
                enabled = actionEnabled
            )
        }
    }
}


/**
 * Named display treatments for story surfaces that sit outside the standard
 * text-role scale. Keeping the styles here prevents one-off raw sizes in screens.
 */
object NexoTypographyTokens {
    val storyAvatarInitials: TextStyle = TextStyle(
        fontSize = 38.sp,
        fontWeight = FontWeight.Bold
    )

    val storyTextCaption: TextStyle = TextStyle(
        fontSize = 25.sp,
        fontWeight = FontWeight.SemiBold
    )
}

/** Type scale shared by feed, profiles, groups, chat and settings. */
private val NexoTypography = Typography().copy(
    headlineLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        fontWeight = FontWeight.Bold
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        fontWeight = FontWeight.Bold
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.Bold
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        fontWeight = FontWeight.SemiBold
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 16.sp,
        lineHeight = 24.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 12.sp,
        lineHeight = 18.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 11.sp,
        lineHeight = 16.sp,
        fontWeight = FontWeight.Medium
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Default,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        fontWeight = FontWeight.SemiBold
    )
)

object NexoElevation {
    val flat = 0.dp
    val card = 1.dp
    val raised = 3.dp
    val dialog = 6.dp
}

/** Consistent circular member avatar with initials fallback and image-error handling. */
@Composable
fun NexoAvatar(
    imageUrl: String?,
    displayName: String,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    contentDescription: String? = null,
    fallbackIcon: ImageVector? = null
) {
    val initials = displayName.trim()
        .split(Regex("\\s+"))
        .mapNotNull { it.firstOrNull() }
        .take(2)
        .joinToString("")
        .uppercase()
        .ifBlank { "N" }
    val accessibilityLabel = contentDescription?.trim()?.takeIf { it.isNotEmpty() }
        ?: displayName.trim().ifBlank { "NEXO member" }

    Surface(
        modifier = modifier.size(size),
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceVariant
    ) {
        if (imageUrl.isNullOrBlank()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (fallbackIcon != null) {
                    Icon(
                        fallbackIcon,
                        contentDescription = accessibilityLabel,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        initials,
                        modifier = Modifier.semantics {
                            this.contentDescription = accessibilityLabel
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        } else {
            SubcomposeAsyncImage(
                model = imageUrl,
                contentDescription = accessibilityLabel,
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop,
                loading = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            initials,
                            modifier = Modifier.semantics {
                                this.contentDescription = accessibilityLabel
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                },
                error = {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            initials,
                            modifier = Modifier.semantics {
                                this.contentDescription = accessibilityLabel
                            },
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
            )
        }
    }
}

/**
 * Accessible icon-only action with a consistent minimum touch target.
 * The descriptive label is exposed through the merged IconButton semantics.
 */
@Composable
fun NexoIconActionButton(
    image: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    loadingDescription: String = "Loading",
    tint: Color = MaterialTheme.colorScheme.onSurface,
    badgeLabel: String? = null
) {
    require(contentDescription.isNotBlank()) {
        "Icon actions must include an accessibility description."
    }
    require(loadingDescription.isNotBlank()) {
        "Loading icon actions must include an accessibility description."
    }
    IconButton(
        onClick = onClick,
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .semantics(mergeDescendants = true) {
                this.contentDescription = contentDescription
                if (loading) stateDescription = loadingDescription
            },
        enabled = enabled && !loading
    ) {
        Box {
            if (loading) {
                NexoInlineProgressIndicator(
                    description = loadingDescription,
                    size = 18.dp
                )
            } else {
                Icon(
                    imageVector = image,
                    contentDescription = null,
                    tint = tint
                )
            }
            badgeLabel?.takeIf { it.isNotBlank() }?.let { label ->
                Badge(modifier = Modifier.align(Alignment.TopEnd)) {
                    Text(label)
                }
            }
        }
    }
}

/** Shared outlined input treatment for forms across the NEXO app. */
@Composable
fun NexoOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    supportingText: (@Composable () -> Unit)? = null,
    singleLine: Boolean = false,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    shape: Shape = MaterialTheme.shapes.medium,
    isError: Boolean = false,
    trailingIcon: (@Composable () -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        enabled = enabled,
        label = label,
        placeholder = placeholder,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        visualTransformation = visualTransformation,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        supportingText = supportingText,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        shape = shape,
        isError = isError
    )
}

/** Standard primary action with a consistent loading/disabled state. */
@Composable
fun NexoPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding
) {
    Button(
        onClick = onClick,
        modifier = modifier.sizeIn(minHeight = 48.dp).semantics {
            if (loading) stateDescription = "Loading"
        },
        enabled = enabled && !loading,
        shape = MaterialTheme.shapes.medium,
        contentPadding = contentPadding,
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = contentColor
        )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = contentColor
                )
                Spacer(Modifier.size(NexoSpacing.xs))
            } else if (leadingIcon != null) {
                leadingIcon()
                Spacer(Modifier.size(NexoSpacing.xs))
            }
            Text(text)
        }
    }
}

/** Standard secondary action matching the shared shape and spacing tokens. */
@Composable
fun NexoOutlinedActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    contentColor: Color = MaterialTheme.colorScheme.primary,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.sizeIn(minHeight = 48.dp).semantics {
            if (loading) stateDescription = "Loading"
        },
        enabled = enabled && !loading,
        shape = MaterialTheme.shapes.medium,
        contentPadding = contentPadding,
        colors = ButtonDefaults.outlinedButtonColors(contentColor = contentColor)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = contentColor
            )
            Spacer(Modifier.size(NexoSpacing.xs))
        } else if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.size(NexoSpacing.xs))
        }
        Text(text)
    }
}

/** Full-slot outlined action for rows that need custom content rather than a single label. */
@Composable
fun NexoOutlinedButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.medium,
    colors: androidx.compose.material3.ButtonColors = ButtonDefaults.outlinedButtonColors(),
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    interactionSource: androidx.compose.foundation.interaction.MutableInteractionSource? = null,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier.sizeIn(minHeight = 48.dp),
        enabled = enabled,
        shape = shape,
        colors = colors,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

/** Shared text-button treatment with the full Material content slot for dialog and inline actions. */
@Composable
fun NexoTextButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    shape: Shape = MaterialTheme.shapes.medium,
    colors: androidx.compose.material3.ButtonColors = ButtonDefaults.textButtonColors(),
    contentPadding: PaddingValues = PaddingValues(
        horizontal = NexoSpacing.md,
        vertical = NexoSpacing.xs
    ),
    interactionSource: androidx.compose.foundation.interaction.MutableInteractionSource? = null,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.sizeIn(minHeight = 48.dp),
        enabled = enabled,
        shape = shape,
        colors = colors,
        contentPadding = contentPadding,
        interactionSource = interactionSource,
        content = content
    )
}

/** Underlined text link with a single labelled button action. */
@Composable
fun NexoTextLink(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    actionLabel: String = "Open $text"
) {
    Text(
        text = text,
        modifier = modifier
            .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
            .clickable(
                onClickLabel = actionLabel,
                role = Role.Button,
                onClick = onClick
            ),
        color = MaterialTheme.colorScheme.primary,
        textDecoration = TextDecoration.Underline,
        style = MaterialTheme.typography.bodyMedium
    )
}

/** One accessible radio action; the visual RadioButton is deliberately non-clickable. */
@Composable
fun NexoRadioOption(
    title: String,
    supportingText: String? = null,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(vertical = NexoSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled
        )
        Column {
            Text(title, fontWeight = FontWeight.SemiBold)
            supportingText?.takeIf { it.isNotBlank() }?.let {
                Text(
                    it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/** Lightweight text action for toolbar, inline and dialog actions. */
@Composable
fun NexoTextActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    leadingIcon: (@Composable () -> Unit)? = null,
    contentColor: Color = MaterialTheme.colorScheme.primary
) {
    TextButton(
        onClick = onClick,
        modifier = modifier.sizeIn(minHeight = 48.dp).semantics {
            if (loading) stateDescription = "Loading"
        },
        enabled = enabled && !loading,
        colors = ButtonDefaults.textButtonColors(contentColor = contentColor)
    ) {
        if (loading) {
            CircularProgressIndicator(
                modifier = Modifier.size(16.dp),
                strokeWidth = 2.dp,
                color = contentColor
            )
            Spacer(Modifier.size(NexoSpacing.xs))
        } else if (leadingIcon != null) {
            leadingIcon()
            Spacer(Modifier.size(NexoSpacing.xs))
        }
        Text(text)
    }
}

/** Semantic separator used between social cards, message rows and settings groups. */
@Composable
fun NexoDivider(
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.outlineVariant
) {
    HorizontalDivider(
        modifier = modifier,
        thickness = 1.dp,
        color = color
    )
}
