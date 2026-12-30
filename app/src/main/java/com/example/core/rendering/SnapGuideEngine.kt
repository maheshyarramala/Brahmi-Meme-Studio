package com.example.core.rendering

import kotlin.math.abs

enum class CompositionGridMode(val label: String, val divisions: Int) {
    OFF("Off", 0),
    SPLIT_2X2("2×2", 2),
    THIRDS_3X3("3×3", 3),
    GRID_4X4("4×4", 4)
}

enum class SnapTargetKind {
    CANVAS_CENTER,
    THIRD,
    MARGIN,
    OTHER_LAYER
}

data class SnapGuideLine(
    val positionFraction: Float,
    val kind: SnapTargetKind
)

data class SnapResult(
    val snappedX: Float,
    val snappedY: Float,
    val verticalGuides: List<SnapGuideLine>,
    val horizontalGuides: List<SnapGuideLine>
)

/**
 * Pure-Kotlin magnetic alignment guide engine inspired by PixelLab & Figma.
 * Computes snap targets against canvas center, rule-of-thirds / grid lines,
 * safe margins, and other visible layers' centers while dragging.
 */
object SnapGuideEngine {
    const val DEFAULT_THRESHOLD = 0.022f
    private val MARGIN_LINES = floatArrayOf(0.08f, 0.92f)
    private val THIRD_LINES = floatArrayOf(1f / 3f, 2f / 3f)

    fun computeSnap(
        candidateX: Float,
        candidateY: Float,
        otherLayerCentersX: List<Float>,
        otherLayerCentersY: List<Float>,
        gridMode: CompositionGridMode = CompositionGridMode.OFF,
        threshold: Float = DEFAULT_THRESHOLD
    ): SnapResult {
        val xTargets = buildTargets(otherLayerCentersX, gridMode)
        val yTargets = buildTargets(otherLayerCentersY, gridMode)

        val bestX = findClosestTarget(candidateX, xTargets, threshold)
        val bestY = findClosestTarget(candidateY, yTargets, threshold)

        return SnapResult(
            snappedX = bestX?.positionFraction ?: candidateX,
            snappedY = bestY?.positionFraction ?: candidateY,
            verticalGuides = if (bestX != null) listOf(bestX) else emptyList(),
            horizontalGuides = if (bestY != null) listOf(bestY) else emptyList()
        )
    }

    private fun buildTargets(
        otherLayerCenters: List<Float>,
        gridMode: CompositionGridMode
    ): List<SnapGuideLine> = buildList {
        add(SnapGuideLine(0.5f, SnapTargetKind.CANVAS_CENTER))
        otherLayerCenters.forEach { pos ->
            if (pos in 0.02f..0.98f) {
                add(SnapGuideLine(pos, SnapTargetKind.OTHER_LAYER))
            }
        }
        when (gridMode) {
            CompositionGridMode.OFF -> {
                THIRD_LINES.forEach { add(SnapGuideLine(it, SnapTargetKind.THIRD)) }
            }
            CompositionGridMode.SPLIT_2X2 -> {
                // Center already added
            }
            CompositionGridMode.THIRDS_3X3 -> {
                THIRD_LINES.forEach { add(SnapGuideLine(it, SnapTargetKind.THIRD)) }
            }
            CompositionGridMode.GRID_4X4 -> {
                add(SnapGuideLine(0.25f, SnapTargetKind.THIRD))
                add(SnapGuideLine(0.75f, SnapTargetKind.THIRD))
            }
        }
        MARGIN_LINES.forEach { add(SnapGuideLine(it, SnapTargetKind.MARGIN)) }
    }

    private fun findClosestTarget(
        value: Float,
        targets: List<SnapGuideLine>,
        threshold: Float
    ): SnapGuideLine? {
        var best: SnapGuideLine? = null
        var bestDist = threshold
        for (target in targets) {
            val dist = abs(value - target.positionFraction)
            if (dist <= bestDist) {
                // Prefer canvas center / other layers slightly when tied
                if (best == null || dist < bestDist - 0.001f ||
                    (abs(dist - bestDist) <= 0.001f && priorityOf(target.kind) > priorityOf(best.kind))
                ) {
                    best = target
                    bestDist = dist
                }
            }
        }
        return best
    }

    private fun priorityOf(kind: SnapTargetKind): Int = when (kind) {
        SnapTargetKind.CANVAS_CENTER -> 4
        SnapTargetKind.OTHER_LAYER -> 3
        SnapTargetKind.THIRD -> 2
        SnapTargetKind.MARGIN -> 1
    }
}
