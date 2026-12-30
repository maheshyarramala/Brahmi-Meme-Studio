package com.example.core.video

import com.example.domain.model.CaptionAnimationPreset
import com.example.domain.model.Keyframe
import com.example.domain.model.KeyframeEasing
import com.example.domain.model.TransitionType
import kotlin.math.pow
import kotlin.math.sin

data class EvaluatedTransform(
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val translateXFraction: Float = 0f,
    val translateYFraction: Float = 0f,
    val visibleCharFraction: Float = 1f,
    val visibleWordFraction: Float = 1f
)

/**
 * Pure keyframe interpolation and caption animation preset engine.
 * Used identically by PreviewRenderer and ExportEngine for consistent animation timing.
 */
object KeyframeEngine {

    fun interpolate(
        keyframes: List<Keyframe>,
        timeOffsetMs: Long,
        fallbackX: Float = 0.5f,
        fallbackY: Float = 0.5f,
        fallbackScale: Float = 1f,
        fallbackRotation: Float = 0f,
        fallbackOpacity: Float = 1f
    ): EvaluatedTransform {
        if (keyframes.isEmpty()) {
            return EvaluatedTransform(fallbackX, fallbackY, fallbackScale, fallbackRotation, fallbackOpacity)
        }
        val sorted = keyframes.sortedBy { it.timeOffsetMs }
        if (timeOffsetMs <= sorted.first().timeOffsetMs) {
            val k = sorted.first()
            return EvaluatedTransform(k.x, k.y, k.scale, k.rotationDeg, k.opacity)
        }
        if (timeOffsetMs >= sorted.last().timeOffsetMs) {
            val k = sorted.last()
            return EvaluatedTransform(k.x, k.y, k.scale, k.rotationDeg, k.opacity)
        }
        val rightIdx = sorted.indexOfFirst { it.timeOffsetMs >= timeOffsetMs }
        val a = sorted[rightIdx - 1]
        val b = sorted[rightIdx]
        val span = (b.timeOffsetMs - a.timeOffsetMs).coerceAtLeast(1L).toFloat()
        val rawT = ((timeOffsetMs - a.timeOffsetMs).toFloat() / span).coerceIn(0f, 1f)
        val t = applyEasing(rawT, b.easing)
        return EvaluatedTransform(
            x = lerp(a.x, b.x, t),
            y = lerp(a.y, b.y, t),
            scale = lerp(a.scale, b.scale, t),
            rotationDeg = lerp(a.rotationDeg, b.rotationDeg, t),
            opacity = lerp(a.opacity, b.opacity, t).coerceIn(0f, 1f)
        )
    }

    fun evaluateCaptionPreset(
        preset: CaptionAnimationPreset,
        offsetMs: Long,
        durationMs: Long
    ): EvaluatedTransform {
        val dur = durationMs.coerceAtLeast(400L).toFloat()
        val introMs = minOf(450f, dur * 0.35f)
        val introT = (offsetMs.toFloat() / introMs).coerceIn(0f, 1f)
        return when (preset) {
            CaptionAnimationPreset.NONE -> EvaluatedTransform()
            CaptionAnimationPreset.FADE -> EvaluatedTransform(opacity = introT)
            CaptionAnimationPreset.POP_IN -> {
                val eased = 1f - (1f - introT).pow(3)
                EvaluatedTransform(scale = 0.4f + eased * 0.6f, opacity = introT)
            }
            CaptionAnimationPreset.SLIDE_UP -> {
                val eased = 1f - (1f - introT).pow(3)
                EvaluatedTransform(translateYFraction = (1f - eased) * 0.14f, opacity = introT)
            }
            CaptionAnimationPreset.BOUNCE -> {
                val bounce = if (introT < 1f) {
                    1f + sin(introT * Math.PI.toFloat() * 1.4f) * 0.28f * (1f - introT)
                } else 1f
                EvaluatedTransform(scale = bounce, opacity = introT.coerceIn(0f, 1f))
            }
            CaptionAnimationPreset.TYPEWRITER -> {
                val frac = (offsetMs.toFloat() / (dur * 0.6f)).coerceIn(0.05f, 1f)
                EvaluatedTransform(visibleCharFraction = frac)
            }
            CaptionAnimationPreset.ZOOM_PULSE -> {
                val pulse = 1f + sin((offsetMs / 280f)) * 0.06f
                EvaluatedTransform(scale = pulse)
            }
            CaptionAnimationPreset.SHAKE -> {
                val shakeX = sin(offsetMs / 42f) * 0.018f
                val shakeRot = sin(offsetMs / 55f) * 4.5f
                EvaluatedTransform(translateXFraction = shakeX, rotationDeg = shakeRot)
            }
            CaptionAnimationPreset.ROTATE -> {
                val eased = 1f - (1f - introT).pow(3)
                EvaluatedTransform(
                    scale = 0.55f + eased * 0.45f,
                    rotationDeg = (1f - eased) * -360f,
                    opacity = introT
                )
            }
            CaptionAnimationPreset.WORD_BY_WORD -> {
                val frac = (offsetMs.toFloat() / (dur * 0.72f)).coerceIn(0.05f, 1f)
                EvaluatedTransform(visibleWordFraction = frac)
            }
        }
    }

    /** Shared text-reveal helper used by both VideoEditorPreview and AnimatedTextOverlayRenderer. */
    fun resolveAnimatedText(fullText: String, anim: EvaluatedTransform): String {
        if (fullText.isEmpty()) return fullText
        if (anim.visibleWordFraction < 1f) {
            val words = fullText.trim().split(Regex("""\s+""")).filter { it.isNotEmpty() }
            if (words.isEmpty()) return fullText
            val count = kotlin.math.ceil(words.size * anim.visibleWordFraction).toInt().coerceIn(1, words.size)
            return words.take(count).joinToString(" ")
        }
        if (anim.visibleCharFraction < 1f) {
            val count = kotlin.math.ceil(fullText.length * anim.visibleCharFraction).toInt().coerceIn(1, fullText.length)
            return fullText.take(count)
        }
        return fullText
    }

    private fun applyEasing(t: Float, easing: KeyframeEasing): Float = when (easing) {
        KeyframeEasing.LINEAR -> t
        KeyframeEasing.EASE_IN -> t * t
        KeyframeEasing.EASE_OUT -> 1f - (1f - t) * (1f - t)
        KeyframeEasing.EASE_IN_OUT -> if (t < 0.5f) 2f * t * t else 1f - (-2f * t + 2f).pow(2) / 2f
    }

    private fun lerp(a: Float, b: Float, t: Float): Float = a + (b - a) * t
}

/** Evaluates visual transition envelopes for both PreviewRenderer and ExportEngine. */
object TransitionEngine {
    data class TransitionState(
        val alpha: Float = 1f,
        val slideXFraction: Float = 0f,
        val scale: Float = 1f,
        val dipBlackOverlay: Float = 0f
    )

    fun evaluateIn(
        type: TransitionType,
        elapsedInClipMs: Long,
        transitionDurationMs: Long
    ): TransitionState {
        if (type == TransitionType.NONE || transitionDurationMs <= 0L) return TransitionState()
        if (elapsedInClipMs >= transitionDurationMs) return TransitionState()
        val t = (elapsedInClipMs.toFloat() / transitionDurationMs.toFloat()).coerceIn(0f, 1f)
        val eased = 1f - (1f - t) * (1f - t)
        return when (type) {
            TransitionType.NONE -> TransitionState()
            TransitionType.CROSSFADE -> TransitionState(alpha = eased)
            TransitionType.SLIDE_LEFT -> TransitionState(slideXFraction = 1f - eased, alpha = eased)
            TransitionType.SLIDE_RIGHT -> TransitionState(slideXFraction = -(1f - eased), alpha = eased)
            TransitionType.ZOOM_IN -> TransitionState(scale = 0.72f + eased * 0.28f, alpha = eased)
            TransitionType.DIP_BLACK -> TransitionState(dipBlackOverlay = 1f - eased)
        }
    }
}
