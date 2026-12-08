package ru.skvozveka

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** Restore the simple, previously working contract; this is not a performance fix. */
@Composable
internal fun ScreenTransition(
    destination: String,
    modifier: Modifier = Modifier,
    content: @Composable (String) -> Unit,
) {
    Crossfade(
        targetState = destination,
        modifier = modifier.fillMaxSize(),
        animationSpec = tween(140),
        label = "screen",
    ) { target -> content(target) }
}
