package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** Shared visual tokens for the NEXO social and messaging experience. */
object NexoColors {
    val BrandBlue = Color(0xFF0866FF)
    val BrandBlueDark = Color(0xFF4599FF)
    val Purple = Color(0xFF7652D6)
    val Teal = Color(0xFF16A6A1)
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

    MaterialTheme(colorScheme = scheme, shapes = shapes, content = content)
}


/** Shared full-width loading state for screens and content sections. */
@Composable
fun NexoLoadingState(
    message: String = "Loading…",
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.fillMaxWidth().padding(NexoSpacing.xl), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            CircularProgressIndicator()
            Spacer(Modifier.height(NexoSpacing.sm))
            Text(message, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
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
        Text(message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center)
        Spacer(Modifier.height(NexoSpacing.xs))
        OutlinedButton(onClick = onRetry) { Text("Try again") }
    }
}

/** Shared empty state with an optional semantic icon. */
@Composable
fun NexoEmptyState(
    title: String,
    message: String,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.fillMaxSize().padding(NexoSpacing.xl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(NexoSpacing.sm))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Spacer(Modifier.height(NexoSpacing.xs))
        Text(message, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
    }
}

/** Shared card treatment for section-level content across social screens. */
@Composable
fun NexoSurfaceCard(
    modifier: Modifier = Modifier,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        content = content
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
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            if (!subtitle.isNullOrBlank()) {
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (!actionLabel.isNullOrBlank() && onAction != null) {
            TextButton(onClick = onAction, enabled = actionEnabled) { Text(actionLabel) }
        }
    }
}
