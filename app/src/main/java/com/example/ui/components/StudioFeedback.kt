package com.example.ui.components

import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.StudioCoral
import kotlinx.coroutines.delay
import kotlin.math.abs

/**
 * Subtle, platform-safe haptic feedback helper used across studio canvases,
 * snap guides, crop handles, cell swaps, and undo/redo actions.
 * Respects the user's system touch-feedback setting.
 */
object StudioHaptics {
    fun tick(view: View) {
        runCatching {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                HapticFeedbackConstants.CLOCK_TICK
            } else {
                HapticFeedbackConstants.KEYBOARD_TAP
            }
            view.performHapticFeedback(constant)
        }
    }

    fun snap(view: View) {
        runCatching {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                HapticFeedbackConstants.TEXT_HANDLE_MOVE
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            view.performHapticFeedback(constant)
        }
    }

    fun confirm(view: View) {
        runCatching {
            val constant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                HapticFeedbackConstants.CONFIRM
            } else {
                HapticFeedbackConstants.VIRTUAL_KEY
            }
            view.performHapticFeedback(constant)
        }
    }
}

/**
 * Animated floating status pill used across editor preview stages.
 * Smoothly slides/fades in and out, supports tap-to-dismiss, and auto-dismisses
 * transient confirmations after [autoDismissMillis] while keeping persistent
 * mode prompts (e.g., color picker or drag-to-swap) pinned until cleared.
 */
@Composable
fun StudioStatusPill(
    message: String?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    autoDismissMillis: Long = 2600L,
    autoDismiss: Boolean = true,
    compact: Boolean = false
) {
    var lastMessage by remember { mutableStateOf("") }
    if (message != null) lastMessage = message

    val isPersistentPrompt = message != null && (
        message.startsWith("Tap anywhere", ignoreCase = true) ||
            message.startsWith("Drag to another", ignoreCase = true) ||
            message.endsWith("...") ||
            message.endsWith("…")
        )

    LaunchedEffect(message, autoDismiss, autoDismissMillis) {
        if (message != null && autoDismiss && !isPersistentPrompt) {
            delay(autoDismissMillis)
            onDismiss()
        }
    }

    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
        exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
        modifier = modifier
    ) {
        Surface(
            color = Color(0xDD121726),
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, ElectricCyan.copy(alpha = 0.55f)),
            modifier = Modifier
                .padding(if (compact) 6.dp else 8.dp)
                .clickable(onClick = onDismiss)
        ) {
            Text(
                text = lastMessage,
                style = if (compact) MaterialTheme.typography.labelSmall else MaterialTheme.typography.labelMedium,
                color = ElectricCyan,
                modifier = Modifier.padding(
                    horizontal = if (compact) 12.dp else 14.dp,
                    vertical = if (compact) 5.dp else 6.dp
                )
            )
        }
    }
}

/**
 * Heart/favorite icon with a subtle spring scale pop on toggle changes.
 * Skips the bounce on initial composition so scrolling lists never flicker.
 */
@Composable
fun AnimatedFavoriteIcon(
    isFavorite: Boolean,
    contentDescription: String,
    modifier: Modifier = Modifier,
    inactiveTint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconSize: Dp = 20.dp
) {
    val scale = remember { Animatable(1f) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(isFavorite) {
        if (!initialized) {
            initialized = true
        } else {
            scale.snapTo(if (isFavorite) 0.72f else 0.85f)
            scale.animateTo(
                targetValue = 1f,
                animationSpec = spring(
                    dampingRatio = if (isFavorite) Spring.DampingRatioMediumBouncy else Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
        }
    }

    val tint by animateColorAsState(
        targetValue = if (isFavorite) StudioCoral else inactiveTint,
        animationSpec = tween(160),
        label = "favorite_tint"
    )

    Icon(
        imageVector = if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .size(iconSize)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
    )
}

/**
 * Reusable labeled slider row with a tabular live value readout and an animated
 * one-tap Reset icon button (48.dp touch target) whenever the value differs from [defaultValue].
 */
@Composable
fun ResettableSliderRow(
    label: String,
    valueText: String,
    value: Float,
    defaultValue: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    onValueChangeFinished: (() -> Unit)? = null,
    resetEpsilon: Float = 0.01f,
    sliderTestTag: String? = null,
    resetTestTag: String? = null
) {
    val view = LocalView.current
    val isModified = abs(value - defaultValue) > resetEpsilon
    val activeAccent = MaterialTheme.colorScheme.secondary
    val valueTint by animateColorAsState(
        targetValue = if (isModified) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(160),
        label = "slider_value_tint"
    )
    val resetTint by animateColorAsState(
        targetValue = if (isModified) activeAccent else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f),
        animationSpec = tween(160),
        label = "slider_reset_tint"
    )
    val resetScale by animateFloatAsState(
        targetValue = if (isModified) 1f else 0.86f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium),
        label = "slider_reset_scale"
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = valueTint
                )
                IconButton(
                    onClick = {
                        StudioHaptics.tick(view)
                        onValueChange(defaultValue)
                        onValueChangeFinished?.invoke()
                    },
                    enabled = isModified,
                    modifier = if (resetTestTag != null) Modifier.testTag(resetTestTag) else Modifier
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset $label",
                        tint = resetTint,
                        modifier = Modifier
                            .size(18.dp)
                            .graphicsLayer {
                                scaleX = resetScale
                                scaleY = resetScale
                            }
                    )
                }
            }
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            modifier = if (sliderTestTag != null) Modifier.fillMaxWidth().testTag(sliderTestTag) else Modifier.fillMaxWidth()
        )
    }
}
