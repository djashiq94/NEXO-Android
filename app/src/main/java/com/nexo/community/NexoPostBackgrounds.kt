package com.nexo.community

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

data class NexoPostBackgroundPreset(
    val id: String,
    val label: String,
    val colors: List<Color>
)

object NexoPostBackgroundStyles {
    val presets = listOf(
        NexoPostBackgroundPreset("sunset", "Sunset", listOf(Color(0xFFFF6B6B), Color(0xFFFEC163))),
        NexoPostBackgroundPreset("ocean", "Ocean", listOf(Color(0xFF2193B0), Color(0xFF6DD5ED))),
        NexoPostBackgroundPreset("violet", "Violet", listOf(Color(0xFF6A5AE0), Color(0xFFB26DFF))),
        NexoPostBackgroundPreset("mint", "Mint", listOf(Color(0xFF11998E), Color(0xFF38EF7D))),
        NexoPostBackgroundPreset("rose", "Rose", listOf(Color(0xFFD64B78), Color(0xFFFF9A9E))),
        NexoPostBackgroundPreset("midnight", "Midnight", listOf(Color(0xFF232526), Color(0xFF414345)))
    )

    val ids: Set<String> = presets.mapTo(linkedSetOf()) { it.id }

    fun find(styleId: String): NexoPostBackgroundPreset? =
        presets.firstOrNull { it.id == styleId }
}

@Composable
fun NexoPostBackgroundSurface(
    styleId: String,
    content: String,
    modifier: Modifier = Modifier,
    minHeight: Dp = 160.dp
) {
    val preset = NexoPostBackgroundStyles.find(styleId) ?: NexoPostBackgroundStyles.presets.first()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = minHeight)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(preset.colors))
            .padding(NexoSpacing.lg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = content,
            color = Color.White,
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 6,
            overflow = TextOverflow.Ellipsis
        )
    }
}
