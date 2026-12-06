package com.nexo.community

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

internal const val NEXO_REEL_MIN_TRIM_DURATION_MS = 1_000L

internal data class NexoReelTrimRange(
    val startMs: Long,
    val endMs: Long
)

internal fun validateNexoReelTrimRange(
    durationMs: Long,
    startMs: Long,
    endMs: Long
): NexoReelTrimRange {
    require(durationMs >= NEXO_REEL_MIN_TRIM_DURATION_MS) {
        "The selected video is too short to trim."
    }
    require(
        startMs >= 0L &&
            endMs <= durationMs &&
            endMs - startMs >= NEXO_REEL_MIN_TRIM_DURATION_MS
    ) {
        "Choose a video segment that is at least one second long."
    }
    return NexoReelTrimRange(startMs, endMs)
}

internal fun isNexoReelTrimRequired(durationMs: Long, range: NexoReelTrimRange): Boolean =
    range.startMs > 0L || range.endMs < durationMs

internal fun formatNexoReelTimestamp(timeMs: Long): String {
    val totalSeconds = timeMs.coerceAtLeast(0L) / 1_000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return "%02d:%02d".format(java.util.Locale.ROOT, minutes, seconds)
}

@Composable
internal fun NexoReelTrimEditor(
    durationMs: Long,
    startMs: Long,
    endMs: Long,
    enabled: Boolean = true,
    rangeDescription: String = "Reel trim range",
    onRangeChange: (NexoReelTrimRange) -> Unit
) {
    val range = runCatching {
        validateNexoReelTrimRange(durationMs, startMs, endMs)
    }.getOrElse {
        NexoReelTrimRange(0L, durationMs.coerceAtLeast(NEXO_REEL_MIN_TRIM_DURATION_MS))
    }

    Column(verticalArrangement = Arrangement.spacedBy(NexoSpacing.xs)) {
        Text("Trim video", style = MaterialTheme.typography.labelLarge)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Start ${formatNexoReelTimestamp(range.startMs)}", style = MaterialTheme.typography.bodySmall)
            Text("End ${formatNexoReelTimestamp(range.endMs)}", style = MaterialTheme.typography.bodySmall)
        }
        RangeSlider(
            value = range.startMs.toFloat()..range.endMs.toFloat(),
            onValueChange = { proposed ->
                val proposedRange = NexoReelTrimRange(
                    startMs = proposed.start.toLong(),
                    endMs = proposed.endInclusive.toLong()
                )
                if (proposedRange.endMs - proposedRange.startMs >= NEXO_REEL_MIN_TRIM_DURATION_MS) {
                    onRangeChange(proposedRange)
                }
            },
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = rangeDescription
            },
            enabled = enabled,
            valueRange = 0f..durationMs.toFloat()
        )
        Text(
            "Selected ${formatNexoReelTimestamp(range.endMs - range.startMs)} of ${formatNexoReelTimestamp(durationMs)}. At least one second must remain.",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
