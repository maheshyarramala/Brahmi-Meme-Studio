package com.example.ui.components

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Draws subtle fading edge scrims on the left/right edges of a horizontally scrollable container
 * whenever more content is available off-screen in that direction.
 */
fun Modifier.horizontalScrollFade(
    scrollState: ScrollState,
    fadeColor: Color,
    fadeWidth: Dp = 20.dp
): Modifier = this.drawWithContent {
    drawContent()
    val w = fadeWidth.toPx().coerceAtMost(size.width * 0.2f)
    if (scrollState.canScrollBackward && w > 1f) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(fadeColor, Color.Transparent),
                startX = 0f,
                endX = w
            ),
            topLeft = Offset.Zero,
            size = Size(w, size.height)
        )
    }
    if (scrollState.canScrollForward && w > 1f) {
        drawRect(
            brush = Brush.horizontalGradient(
                colors = listOf(Color.Transparent, fadeColor),
                startX = size.width - w,
                endX = size.width
            ),
            topLeft = Offset(size.width - w, 0f),
            size = Size(w, size.height)
        )
    }
}

/**
 * Draws a subtle vertical fade scrim along the bottom edge of a compact scrollable container
 * so users know more controls sit below the fold without blocking touch input.
 */
@Composable
fun VerticalBottomScrollFade(
    fadeColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 20.dp
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color.Transparent, fadeColor)
                )
            )
    )
}
