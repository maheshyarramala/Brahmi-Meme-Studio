package com.example.core.rendering

import kotlin.math.abs
import kotlin.math.hypot

data class NormalizedCropRect(
    val left: Float = 0f,
    val top: Float = 0f,
    val right: Float = 1f,
    val bottom: Float = 1f
) {
    val width: Float get() = (right - left).coerceAtLeast(0f)
    val height: Float get() = (bottom - top).coerceAtLeast(0f)
    val isFull: Boolean get() = left <= 0.002f && top <= 0.002f && right >= 0.998f && bottom >= 0.998f
}

enum class CropDragHandle {
    NONE,
    TOP_LEFT,
    TOP_RIGHT,
    BOTTOM_LEFT,
    BOTTOM_RIGHT,
    LEFT,
    TOP,
    RIGHT,
    BOTTOM,
    MOVE
}

enum class CropAspectLock(val label: String, val ratio: Float?) {
    FREE("Free", null),
    SQUARE("1:1", 1f),
    PORTRAIT_4_5("4:5", 4f / 5f),
    STORY_9_16("9:16", 9f / 16f),
    LANDSCAPE_16_9("16:9", 16f / 9f);

    val isFlippable: Boolean get() = ratio != null && kotlin.math.abs(ratio - 1f) > 0.01f

    fun effectiveRatio(flipOrientation: Boolean): Float? {
        val base = ratio ?: return null
        return if (flipOrientation && isFlippable) 1f / base else base
    }

    fun effectiveLabel(flipOrientation: Boolean): String {
        if (!flipOrientation || !isFlippable) return label
        return when (this) {
            PORTRAIT_4_5 -> "5:4"
            STORY_9_16 -> "16:9"
            LANDSCAPE_16_9 -> "9:16"
            else -> label
        }
    }
}

/**
 * Pure-Kotlin geometry engine for interactive edge/corner/pan crop dragging.
 * Handles pixel-space hit-testing (so hit zones stay comfortable on any aspect ratio),
 * delta-based non-jumping edge clamping, optional aspect-ratio locking, and exact
 * rotation/flip coordinate conversion matching ImageRenderEngine.drawBasePhotoWithAdjustments.
 */
object CropGeometry {

    const val MIN_SPAN = 0.12f
    const val EDGE_SNAP_THRESHOLD = 0.02f

    private fun snapToBorder(value: Float, threshold: Float = EDGE_SNAP_THRESHOLD): Float = when {
        value <= threshold -> 0f
        value >= 1f - threshold -> 1f
        else -> value
    }

    fun formatAspectLabel(ratio: Float): String {
        val r = ratio.coerceIn(0.1f, 10f)
        val known = listOf(
            "1:1" to 1f,
            "4:5" to 4f / 5f,
            "5:4" to 5f / 4f,
            "3:4" to 3f / 4f,
            "4:3" to 4f / 3f,
            "2:3" to 2f / 3f,
            "3:2" to 3f / 2f,
            "9:16" to 9f / 16f,
            "16:9" to 16f / 9f
        )
        val match = known.firstOrNull { abs(r - it.second) <= 0.03f }
        return match?.first ?: String.format(java.util.Locale.US, "%.2f:1", r)
    }

    fun clampRect(rect: NormalizedCropRect, minSpan: Float = MIN_SPAN): NormalizedCropRect {
        val safeMin = minSpan.coerceIn(0.05f, 0.8f)
        val l = rect.left.coerceIn(0f, 1f - safeMin)
        val t = rect.top.coerceIn(0f, 1f - safeMin)
        val r = rect.right.coerceIn(l + safeMin, 1f)
        val b = rect.bottom.coerceIn(t + safeMin, 1f)
        return NormalizedCropRect(l, t, r, b)
    }

    /**
     * Hit-tests corners first, then edges (so dragging the middle of any edge only moves
     * that single edge), then inside the crop box (to pan the entire window).
     */
    fun hitTestHandle(
        touchX: Float,
        touchY: Float,
        rect: NormalizedCropRect,
        viewWidthPx: Float,
        viewHeightPx: Float,
        cornerRadiusPx: Float,
        edgeHalfThicknessPx: Float
    ): CropDragHandle {
        val w = viewWidthPx.coerceAtLeast(1f)
        val h = viewHeightPx.coerceAtLeast(1f)
        val l = rect.left * w
        val t = rect.top * h
        val r = rect.right * w
        val b = rect.bottom * h

        // Adaptive corner radius so very small boxes still expose edge midpoints cleanly
        val effCorner = minOf(
            cornerRadiusPx,
            (r - l) * 0.34f,
            (b - t) * 0.34f
        ).coerceAtLeast(16f)

        // 1. Corners (highest priority)
        val corners = listOf(
            CropDragHandle.TOP_LEFT to hypot((touchX - l).toDouble(), (touchY - t).toDouble()),
            CropDragHandle.TOP_RIGHT to hypot((touchX - r).toDouble(), (touchY - t).toDouble()),
            CropDragHandle.BOTTOM_LEFT to hypot((touchX - l).toDouble(), (touchY - b).toDouble()),
            CropDragHandle.BOTTOM_RIGHT to hypot((touchX - r).toDouble(), (touchY - b).toDouble())
        )
        val nearestCorner = corners.minByOrNull { it.second }
        if (nearestCorner != null && nearestCorner.second <= effCorner) {
            return nearestCorner.first
        }

        // 2. Edges (strictly one axis per edge!)
        val withinY = touchY in (t - edgeHalfThicknessPx)..(b + edgeHalfThicknessPx)
        val withinX = touchX in (l - edgeHalfThicknessPx)..(r + edgeHalfThicknessPx)

        val dLeft = if (withinY) abs(touchX - l) else Float.MAX_VALUE
        val dRight = if (withinY) abs(touchX - r) else Float.MAX_VALUE
        val dTop = if (withinX) abs(touchY - t) else Float.MAX_VALUE
        val dBottom = if (withinX) abs(touchY - b) else Float.MAX_VALUE

        val minEdge = minOf(dLeft, dRight, dTop, dBottom)
        if (minEdge <= edgeHalfThicknessPx) {
            return when (minEdge) {
                dLeft -> CropDragHandle.LEFT
                dRight -> CropDragHandle.RIGHT
                dTop -> CropDragHandle.TOP
                else -> CropDragHandle.BOTTOM
            }
        }

        // 3. Inside crop box -> move entire window
        if (touchX in l..r && touchY in t..b) {
            return CropDragHandle.MOVE
        }

        return CropDragHandle.NONE
    }

    /**
     * Applies a cumulative normalized drag delta from [startRect] without ever jumping
     * or pushing the opposite edge away when hitting the minimum crop span.
     * When [lockedRatio] (w / h) and [photoAspect] (photoW / photoH) are provided,
     * corners and edges maintain the exact visual aspect ratio.
     */
    fun applyDrag(
        startRect: NormalizedCropRect,
        handle: CropDragHandle,
        dxNorm: Float,
        dyNorm: Float,
        minSpan: Float = MIN_SPAN,
        lockedRatio: Float? = null,
        photoAspect: Float = 1f
    ): NormalizedCropRect {
        val safeMin = minSpan.coerceIn(0.05f, 0.8f)
        val s = clampRect(startRect, safeMin)
        if (handle == CropDragHandle.MOVE) {
            val w = s.width
            val h = s.height
            var newL = (s.left + dxNorm).coerceIn(0f, (1f - w).coerceAtLeast(0f))
            var newT = (s.top + dyNorm).coerceIn(0f, (1f - h).coerceAtLeast(0f))
            if (newL <= EDGE_SNAP_THRESHOLD) newL = 0f
            else if (newL + w >= 1f - EDGE_SNAP_THRESHOLD) newL = (1f - w).coerceAtLeast(0f)
            if (newT <= EDGE_SNAP_THRESHOLD) newT = 0f
            else if (newT + h >= 1f - EDGE_SNAP_THRESHOLD) newT = (1f - h).coerceAtLeast(0f)
            return NormalizedCropRect(newL, newT, (newL + w).coerceAtMost(1f), (newT + h).coerceAtMost(1f))
        }

        if (lockedRatio != null && lockedRatio > 0.05f) {
            val pAspect = photoAspect.coerceIn(0.15f, 6f)
            // normWidth / normHeight = lockedRatio / photoAspect
            val normRatio = (lockedRatio / pAspect).coerceIn(0.1f, 10f)
            val minW = maxOf(safeMin, safeMin * normRatio)
            val minH = maxOf(safeMin, safeMin / normRatio)

            fun fitWithAnchor(
                anchorX: Float,
                anchorY: Float,
                targetW: Float,
                leftward: Boolean,
                upward: Boolean
            ): NormalizedCropRect {
                val maxWByX = if (leftward) anchorX else 1f - anchorX
                val maxHByY = if (upward) anchorY else 1f - anchorY
                val maxW = minOf(maxWByX, maxHByY * normRatio).coerceAtLeast(0.05f)
                val w = targetW.coerceIn(minOf(minW, maxW), maxW)
                val h = (w / normRatio).coerceIn(minOf(minH, maxHByY), maxHByY)
                val actualW = h * normRatio
                val l = if (leftward) anchorX - actualW else anchorX
                val t = if (upward) anchorY - h else anchorY
                return clampRect(NormalizedCropRect(l, t, l + actualW, t + h), 0.05f)
            }

            return when (handle) {
                CropDragHandle.NONE -> s
                CropDragHandle.TOP_LEFT -> fitWithAnchor(s.right, s.bottom, s.width - dxNorm, leftward = true, upward = true)
                CropDragHandle.TOP_RIGHT -> fitWithAnchor(s.left, s.bottom, s.width + dxNorm, leftward = false, upward = true)
                CropDragHandle.BOTTOM_LEFT -> fitWithAnchor(s.right, s.top, s.width - dxNorm, leftward = true, upward = false)
                CropDragHandle.BOTTOM_RIGHT -> fitWithAnchor(s.left, s.top, s.width + dxNorm, leftward = false, upward = false)
                CropDragHandle.LEFT -> {
                    val cy = (s.top + s.bottom) / 2f
                    val maxH = minOf(cy, 1f - cy) * 2f
                    val maxW = minOf(s.right, maxH * normRatio)
                    val w = (s.width - dxNorm).coerceIn(minOf(minW, maxW), maxW)
                    val h = w / normRatio
                    clampRect(NormalizedCropRect(s.right - w, cy - h / 2f, s.right, cy + h / 2f), 0.05f)
                }
                CropDragHandle.RIGHT -> {
                    val cy = (s.top + s.bottom) / 2f
                    val maxH = minOf(cy, 1f - cy) * 2f
                    val maxW = minOf(1f - s.left, maxH * normRatio)
                    val w = (s.width + dxNorm).coerceIn(minOf(minW, maxW), maxW)
                    val h = w / normRatio
                    clampRect(NormalizedCropRect(s.left, cy - h / 2f, s.left + w, cy + h / 2f), 0.05f)
                }
                CropDragHandle.TOP -> {
                    val cx = (s.left + s.right) / 2f
                    val maxW = minOf(cx, 1f - cx) * 2f
                    val maxH = minOf(s.bottom, maxW / normRatio)
                    val h = (s.height - dyNorm).coerceIn(minOf(minH, maxH), maxH)
                    val w = h * normRatio
                    clampRect(NormalizedCropRect(cx - w / 2f, s.bottom - h, cx + w / 2f, s.bottom), 0.05f)
                }
                CropDragHandle.BOTTOM -> {
                    val cx = (s.left + s.right) / 2f
                    val maxW = minOf(cx, 1f - cx) * 2f
                    val maxH = minOf(1f - s.top, maxW / normRatio)
                    val h = (s.height + dyNorm).coerceIn(minOf(minH, maxH), maxH)
                    val w = h * normRatio
                    clampRect(NormalizedCropRect(cx - w / 2f, s.top, cx + w / 2f, s.top + h), 0.05f)
                }
                CropDragHandle.MOVE -> s
            }
        }

        return when (handle) {
            CropDragHandle.NONE -> s
            CropDragHandle.LEFT -> s.copy(
                left = snapToBorder((s.left + dxNorm).coerceIn(0f, s.right - safeMin))
                    .coerceIn(0f, s.right - safeMin)
            )
            CropDragHandle.RIGHT -> s.copy(
                right = snapToBorder((s.right + dxNorm).coerceIn(s.left + safeMin, 1f))
                    .coerceIn(s.left + safeMin, 1f)
            )
            CropDragHandle.TOP -> s.copy(
                top = snapToBorder((s.top + dyNorm).coerceIn(0f, s.bottom - safeMin))
                    .coerceIn(0f, s.bottom - safeMin)
            )
            CropDragHandle.BOTTOM -> s.copy(
                bottom = snapToBorder((s.bottom + dyNorm).coerceIn(s.top + safeMin, 1f))
                    .coerceIn(s.top + safeMin, 1f)
            )
            CropDragHandle.TOP_LEFT -> s.copy(
                left = snapToBorder((s.left + dxNorm).coerceIn(0f, s.right - safeMin)).coerceIn(0f, s.right - safeMin),
                top = snapToBorder((s.top + dyNorm).coerceIn(0f, s.bottom - safeMin)).coerceIn(0f, s.bottom - safeMin)
            )
            CropDragHandle.TOP_RIGHT -> s.copy(
                right = snapToBorder((s.right + dxNorm).coerceIn(s.left + safeMin, 1f)).coerceIn(s.left + safeMin, 1f),
                top = snapToBorder((s.top + dyNorm).coerceIn(0f, s.bottom - safeMin)).coerceIn(0f, s.bottom - safeMin)
            )
            CropDragHandle.BOTTOM_LEFT -> s.copy(
                left = snapToBorder((s.left + dxNorm).coerceIn(0f, s.right - safeMin)).coerceIn(0f, s.right - safeMin),
                bottom = snapToBorder((s.bottom + dyNorm).coerceIn(s.top + safeMin, 1f)).coerceIn(s.top + safeMin, 1f)
            )
            CropDragHandle.BOTTOM_RIGHT -> s.copy(
                right = snapToBorder((s.right + dxNorm).coerceIn(s.left + safeMin, 1f)).coerceIn(s.left + safeMin, 1f),
                bottom = snapToBorder((s.bottom + dyNorm).coerceIn(s.top + safeMin, 1f)).coerceIn(s.top + safeMin, 1f)
            )
            CropDragHandle.MOVE -> s
        }
    }

    /** Maps a normalized crop rect from raw source photo space into visual screen space. */
    fun sourceCropToScreenRect(
        source: NormalizedCropRect,
        rotationQuarterTurns: Int,
        flipHorizontal: Boolean,
        flipVertical: Boolean
    ): NormalizedCropRect {
        val turns = ((rotationQuarterTurns % 4) + 4) % 4
        fun forward(x: Float, y: Float): Pair<Float, Float> {
            val fx = if (flipHorizontal) 1f - x else x
            val fy = if (flipVertical) 1f - y else y
            return when (turns) {
                1 -> (1f - fy) to fx
                2 -> (1f - fx) to (1f - fy)
                3 -> fy to (1f - fx)
                else -> fx to fy
            }
        }
        val p1 = forward(source.left, source.top)
        val p2 = forward(source.right, source.bottom)
        return clampRect(
            NormalizedCropRect(
                left = minOf(p1.first, p2.first),
                top = minOf(p1.second, p2.second),
                right = maxOf(p1.first, p2.first),
                bottom = maxOf(p1.second, p2.second)
            )
        )
    }

    /** Maps a normalized crop rect from visual screen space back to raw source photo space. */
    fun screenRectToSourceCrop(
        screen: NormalizedCropRect,
        rotationQuarterTurns: Int,
        flipHorizontal: Boolean,
        flipVertical: Boolean
    ): NormalizedCropRect {
        val turns = ((rotationQuarterTurns % 4) + 4) % 4
        fun inverse(sx: Float, sy: Float): Pair<Float, Float> {
            val (rx, ry) = when (turns) {
                1 -> sy to (1f - sx)
                2 -> (1f - sx) to (1f - sy)
                3 -> (1f - sy) to sx
                else -> sx to sy
            }
            val x = if (flipHorizontal) 1f - rx else rx
            val y = if (flipVertical) 1f - ry else ry
            return x to y
        }
        val p1 = inverse(screen.left, screen.top)
        val p2 = inverse(screen.right, screen.bottom)
        return clampRect(
            NormalizedCropRect(
                left = minOf(p1.first, p2.first),
                top = minOf(p1.second, p2.second),
                right = maxOf(p1.first, p2.first),
                bottom = maxOf(p1.second, p2.second)
            )
        )
    }

    /** Computes a centered crop rect matching [targetRatio] (w / h) inside an image of [photoRatio]. */
    fun centeredAspectCrop(photoRatio: Float, targetRatio: Float): NormalizedCropRect {
        val p = photoRatio.coerceIn(0.2f, 5f)
        val t = targetRatio.coerceIn(0.2f, 5f)
        return if (p > t) {
            val normW = (t / p).coerceIn(MIN_SPAN, 1f)
            val padX = (1f - normW) / 2f
            NormalizedCropRect(padX, 0f, 1f - padX, 1f)
        } else {
            val normH = (p / t).coerceIn(MIN_SPAN, 1f)
            val padY = (1f - normH) / 2f
            NormalizedCropRect(0f, padY, 1f, 1f - padY)
        }
    }
}
