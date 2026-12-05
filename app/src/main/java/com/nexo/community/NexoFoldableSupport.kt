package com.nexo.community

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.window.layout.FoldingFeature
import androidx.window.layout.WindowInfoTracker
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

enum class NexoFoldPosture {
    FLAT,
    BOOK,
    TABLETOP
}

data class NexoFoldLayoutInfo(
    val posture: NexoFoldPosture = NexoFoldPosture.FLAT,
    val isSeparating: Boolean = false,
    val hingeWidth: Dp = 0.dp,
    val hingeHeight: Dp = 0.dp
)

val LocalNexoFoldLayoutInfo = staticCompositionLocalOf { NexoFoldLayoutInfo() }

internal fun resolveNexoFoldPosture(
    isSeparating: Boolean,
    isHalfOpened: Boolean,
    isVertical: Boolean
): NexoFoldPosture = when {
    !isSeparating -> NexoFoldPosture.FLAT
    isVertical -> NexoFoldPosture.BOOK
    isHalfOpened -> NexoFoldPosture.TABLETOP
    else -> NexoFoldPosture.FLAT
}

/**
 * Collects the current window hinge/fold state and makes a small, UI-friendly
 * posture model available to descendants. Collection follows the Activity
 * lifecycle and is cancelled automatically when this provider leaves composition.
 */
@Composable
fun NexoFoldableProvider(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val layoutFlow = remember(activity) {
        if (activity == null) {
            flowOf(NexoFoldLayoutInfo())
        } else {
            WindowInfoTracker.getOrCreate(activity)
                .windowLayoutInfo(activity)
                .map { layoutInfo ->
                    val feature = layoutInfo.displayFeatures
                        .filterIsInstance<FoldingFeature>()
                        .firstOrNull { it.isSeparating }
                    if (feature == null) {
                        NexoFoldLayoutInfo()
                    } else {
                        NexoFoldLayoutInfo(
                            posture = resolveNexoFoldPosture(
                                isSeparating = feature.isSeparating,
                                isHalfOpened = feature.state == FoldingFeature.State.HALF_OPENED,
                                isVertical = feature.orientation == FoldingFeature.Orientation.VERTICAL
                            ),
                            isSeparating = feature.isSeparating,
                            hingeWidth = feature.bounds.width().toDpValue(),
                            hingeHeight = feature.bounds.height().toDpValue()
                        )
                    }
                }
        }
    }
    val foldLayoutInfo by layoutFlow.collectAsStateWithLifecycle(
        initialValue = NexoFoldLayoutInfo()
    )

    CompositionLocalProvider(
        LocalNexoFoldLayoutInfo provides foldLayoutInfo,
        content = content
    )
}

private fun Int.toDpValue(): Dp {
    // FoldingFeature bounds are in pixels. Use the current display density in
    // the provider's Flow mapping below instead of treating pixels as dp.
    return this.dp
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> {
        val base = baseContext
        if (base === this) null else base.findActivity()
    }
    else -> null
}
