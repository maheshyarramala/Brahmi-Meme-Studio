package com.example.core.video

import androidx.media3.common.OverlaySettings
import androidx.media3.common.VideoCompositorSettings
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.StaticOverlaySettings
import com.example.domain.model.VideoClip

/**
 * Pure descriptor for one composited overlay layer sequence inside Media3 Composition.
 */
data class CompositedOverlaySpec(
    val inputId: Int,
    val clip: VideoClip
)

/**
 * Multi-track VideoCompositorSettings implementation for Brahmi Meme Studio.
 * Handles Picture-in-Picture (PiP) video tracks, image overlay tracks,
 * normalized anchor placement, per-track opacity, keyframe-animated motion,
 * scale, rotation, and timestamp visibility windows.
 */
@UnstableApi
class VideoCompositorBuilder(
    private val outputWidth: Int,
    private val outputHeight: Int,
    private val overlays: List<CompositedOverlaySpec>
) : VideoCompositorSettings {

    override fun getOutputSize(inputSizes: List<Size>): Size =
        Size(outputWidth.coerceAtLeast(16), outputHeight.coerceAtLeast(16))

    override fun getOverlaySettings(inputId: Int, presentationTimeUs: Long): OverlaySettings {
        val timeMs = (presentationTimeUs / 1000L).coerceAtLeast(0L)
        val spec = overlays.firstOrNull {
            it.inputId == inputId && timeMs >= it.clip.timelineStartMs && timeMs <= it.clip.timelineEndMs
        } ?: return StaticOverlaySettings.Builder()
            .setAlphaScale(0f)
            .setScale(0.001f, 0.001f)
            .build()

        val clip = spec.clip

        val offsetMs = (timeMs - clip.timelineStartMs).coerceAtLeast(0L)
        val kf = KeyframeEngine.interpolate(
            keyframes = clip.keyframes,
            timeOffsetMs = offsetMs,
            fallbackX = clip.pipX,
            fallbackY = clip.pipY,
            fallbackScale = clip.pipScale,
            fallbackRotation = clip.rotationQuarterTurns * 90f,
            fallbackOpacity = clip.opacity
        )

        val transition = TransitionEngine.evaluateIn(
            clip.transitionIn,
            offsetMs,
            clip.transitionDurationMs
        )

        // Convert normalized [0..1] top-left coords to Media3 NDC [-1..1] bottom-left coords
        val ndcX = ((kf.x + transition.slideXFraction) * 2f - 1f).coerceIn(-1.5f, 1.5f)
        val ndcY = (1f - kf.y * 2f).coerceIn(-1.5f, 1.5f)
        val finalScale = (kf.scale * transition.scale).coerceIn(0.05f, 4f)
        val flipX = if (clip.flipHorizontal) -1f else 1f
        val flipY = if (clip.flipVertical) -1f else 1f
        val alpha = (kf.opacity * transition.alpha).coerceIn(0f, 1f)

        return StaticOverlaySettings.Builder()
            .setOverlayFrameAnchor(0f, 0f)
            .setBackgroundFrameAnchor(ndcX, ndcY)
            .setScale(finalScale * flipX, finalScale * flipY)
            .setRotationDegrees(kf.rotationDeg)
            .setAlphaScale(alpha)
            .build()
    }
}
