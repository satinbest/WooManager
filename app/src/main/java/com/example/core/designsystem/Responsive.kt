package com.example.core.designsystem

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class WindowWidthMode {
    COMPACT,   // Phones (< 600.dp)
    MEDIUM,    // Small tablets / foldables (600.dp .. 839.dp)
    EXPANDED,  // Tablets / desktops (>= 840.dp)
}

fun widthModeFor(maxWidth: Dp): WindowWidthMode = when {
    maxWidth >= 840.dp -> WindowWidthMode.EXPANDED
    maxWidth >= 600.dp -> WindowWidthMode.MEDIUM
    else -> WindowWidthMode.COMPACT
}

@Composable
fun ResponsiveCenteredContainer(
    maxWidth: Dp = 760.dp,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = maxWidth),
        ) {
            content()
        }
    }
}
