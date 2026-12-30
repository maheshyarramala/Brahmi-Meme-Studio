package com.example.ui.components

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Stable
class PersistedPanelState(
    initialOffsetDp: Float,
    initialExpanded: Boolean,
    private val onPersist: (offsetDp: Float, expanded: Boolean) -> Unit
) {
    var heightOffsetDp by mutableFloatStateOf(initialOffsetDp)
        private set
    var isExpanded by mutableStateOf(initialExpanded)
        private set
    var isDragging by mutableStateOf(false)
        internal set

    fun toggleExpanded() {
        isExpanded = !isExpanded
        heightOffsetDp = 0f
        onPersist(heightOffsetDp, isExpanded)
    }

    fun updateOffset(nextOffsetDp: Float) {
        heightOffsetDp = nextOffsetDp
        onPersist(heightOffsetDp, isExpanded)
    }

    fun reset() {
        isExpanded = false
        heightOffsetDp = 0f
        onPersist(heightOffsetDp, isExpanded)
    }
}

/**
 * Remembers an editor tool panel's dragged height offset and expanded state across sessions.
 */
@Composable
fun rememberPersistedPanelState(key: String): PersistedPanelState {
    val context = LocalContext.current
    return remember(context, key) {
        val prefs = context.getSharedPreferences("editor_panel_prefs", Context.MODE_PRIVATE)
        val initialOffset = prefs.getFloat("${key}_offset_dp", 0f)
        val initialExpanded = prefs.getBoolean("${key}_expanded", false)
        PersistedPanelState(initialOffset, initialExpanded) { offset, expanded ->
            prefs.edit()
                .putFloat("${key}_offset_dp", offset)
                .putBoolean("${key}_expanded", expanded)
                .apply()
        }
    }
}

/**
 * Drag-and-tap resize handle bar positioned above contextual editor tool panels.
 * Dragging vertically resizes the panel smoothly; tapping toggles expanded height;
 * double-tapping resets to the compact default height.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EditorPanelResizeHandle(
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onDragDeltaDp: (Dp) -> Unit,
    onResetHeight: (() -> Unit)? = null,
    onDragStateChange: ((Boolean) -> Unit)? = null,
    label: String? = null,
    testTagPrefix: String = "panel_resize",
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val hapticView = LocalView.current
    var isHandlePressedDrag by remember { mutableStateOf(false) }

    val activeTint by animateColorAsState(
        targetValue = if (isExpanded || isHandlePressedDrag) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(160),
        label = "resize_handle_tint"
    )
    val pillColor by animateColorAsState(
        targetValue = if (isHandlePressedDrag) {
            MaterialTheme.colorScheme.secondary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(140),
        label = "resize_pill_color"
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .combinedClickable(
                onClick = {
                    StudioHaptics.tick(hapticView)
                    onToggleExpand()
                },
                onDoubleClick = onResetHeight?.let { reset ->
                    {
                        StudioHaptics.snap(hapticView)
                        reset()
                    }
                }
            )
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragStart = {
                        isHandlePressedDrag = true
                        onDragStateChange?.invoke(true)
                    },
                    onDragEnd = {
                        isHandlePressedDrag = false
                        onDragStateChange?.invoke(false)
                    },
                    onDragCancel = {
                        isHandlePressedDrag = false
                        onDragStateChange?.invoke(false)
                    },
                    onVerticalDrag = { _, dragAmountPx ->
                        val deltaDp = with(density) { (-dragAmountPx).toDp() }
                        onDragDeltaDp(deltaDp)
                    }
                )
            }
            .testTag("${testTagPrefix}_handle")
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            val leftLabel = label ?: if (onResetHeight != null) "Drag · 2× Reset" else null
            if (!leftLabel.isNullOrBlank()) {
                Text(
                    text = leftLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (label != null) {
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.9f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f)
                    },
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.align(Alignment.CenterStart)
                )
            }
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(if (isHandlePressedDrag) 52.dp else 42.dp)
                    .height(4.dp)
                    .clip(RoundedCornerShape(50))
                    .background(pillColor)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                modifier = Modifier.align(Alignment.CenterEnd)
            ) {
                Text(
                    text = if (isExpanded) "Shrink" else "Expand",
                    style = MaterialTheme.typography.labelSmall,
                    color = activeTint,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.KeyboardArrowUp,
                    contentDescription = if (isExpanded) "Shrink editing panel" else "Expand editing panel",
                    tint = activeTint,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
