package com.example.core.rendering

import android.graphics.Bitmap
import kotlin.math.roundToInt

/**
 * Control point on a normalized [0f..1f] × [0f..1f] tonal curve.
 * x = input luminance/channel value, y = output luminance/channel value.
 */
data class CurvePoint(val x: Float, val y: Float)

/**
 * Offline RGB tonal curves engine supporting Master (luminance/RGB), Red, Green, and Blue curves.
 * Generates 256-entry lookup tables using monotone cubic interpolation (Fritsch-Carlson) so curves
 * stay smooth without ringing/overshoot, matching professional photo editors.
 */
object RgbCurvesEngine {

    val DEFAULT_POINTS: List<CurvePoint> = listOf(CurvePoint(0f, 0f), CurvePoint(1f, 1f))

    /** Compact deterministic serialization: "0.000:0.000,0.500:0.620,1.000:1.000". */
    fun encodePoints(points: List<CurvePoint>): String {
        val norm = normalizePoints(points)
        if (isIdentity(norm)) return ""
        return norm.joinToString(",") { "${"%.3f".format(java.util.Locale.US, it.x)}:${"%.3f".format(java.util.Locale.US, it.y)}" }
    }

    /** Parses encoded curve string back into normalized points, falling back to linear identity. */
    fun decodePoints(raw: String?): List<CurvePoint> {
        if (raw.isNullOrBlank()) return DEFAULT_POINTS
        val parsed = raw.split(",").mapNotNull { token ->
            val parts = token.trim().split(":")
            if (parts.size != 2) return@mapNotNull null
            val x = parts[0].toFloatOrNull() ?: return@mapNotNull null
            val y = parts[1].toFloatOrNull() ?: return@mapNotNull null
            if (!x.isFinite() || !y.isFinite()) return@mapNotNull null
            CurvePoint(x.coerceIn(0f, 1f), y.coerceIn(0f, 1f))
        }
        return if (parsed.size < 2) DEFAULT_POINTS else normalizePoints(parsed)
    }

    /** Returns sorted, deduplicated control points pinned at x=0 and x=1 endpoints. */
    fun normalizePoints(points: List<CurvePoint>): List<CurvePoint> {
        if (points.isEmpty()) return DEFAULT_POINTS
        val clamped = points
            .filter { it.x.isFinite() && it.y.isFinite() }
            .map { CurvePoint(it.x.coerceIn(0f, 1f), it.y.coerceIn(0f, 1f)) }
            .sortedBy { it.x }
        if (clamped.isEmpty()) return DEFAULT_POINTS
        val dedup = mutableListOf<CurvePoint>()
        for (pt in clamped) {
            if (dedup.isNotEmpty() && kotlin.math.abs(pt.x - dedup.last().x) < 0.004f) {
                dedup[dedup.lastIndex] = pt
            } else {
                dedup.add(pt)
            }
        }
        val firstY = if (dedup.first().x > 0.005f) 0f else dedup.first().y
        val lastY = if (dedup.last().x < 0.995f) 1f else dedup.last().y
        if (dedup.first().x > 0.005f) dedup.add(0, CurvePoint(0f, firstY))
        if (dedup.last().x < 0.995f) dedup.add(CurvePoint(1f, lastY))
        return dedup.take(9)
    }

    /** True when every control point lies essentially on the diagonal y = x. */
    fun isIdentity(points: List<CurvePoint>): Boolean {
        val norm = normalizePoints(points)
        if (norm.size < 2) return true
        return norm.all { kotlin.math.abs(it.x - it.y) < 0.006f }
    }

    fun hasAnyActiveCurve(
        master: String,
        red: String,
        green: String,
        blue: String
    ): Boolean = !isIdentity(decodePoints(master)) ||
        !isIdentity(decodePoints(red)) ||
        !isIdentity(decodePoints(green)) ||
        !isIdentity(decodePoints(blue))

    /** Builds a smooth 256-entry [0..255] lookup table using monotone cubic Hermite interpolation. */
    fun buildLut(rawPoints: List<CurvePoint>): IntArray {
        val pts = normalizePoints(rawPoints)
        val n = pts.size
        if (n < 2 || isIdentity(pts)) {
            return IntArray(256) { it }
        }
        val xs = FloatArray(n) { pts[it].x }
        val ys = FloatArray(n) { pts[it].y }
        val secants = FloatArray(n - 1)
        for (i in 0 until n - 1) {
            val dx = (xs[i + 1] - xs[i]).coerceAtLeast(1e-5f)
            secants[i] = (ys[i + 1] - ys[i]) / dx
        }
        val tangents = FloatArray(n)
        tangents[0] = secants[0]
        tangents[n - 1] = secants[n - 2]
        for (i in 1 until n - 1) {
            tangents[i] = if (secants[i - 1] * secants[i] <= 0f) 0f else (secants[i - 1] + secants[i]) * 0.5f
        }
        // Fritsch-Carlson monotonicity limiter prevents overshoot
        for (i in 0 until n - 1) {
            val d = secants[i]
            if (kotlin.math.abs(d) < 1e-6f) {
                tangents[i] = 0f
                tangents[i + 1] = 0f
            } else {
                val a = tangents[i] / d
                val b = tangents[i + 1] / d
                val s = a * a + b * b
                if (s > 9f) {
                    val t = 3f / kotlin.math.sqrt(s)
                    tangents[i] = t * a * d
                    tangents[i + 1] = t * b * d
                }
            }
        }

        val lut = IntArray(256)
        var seg = 0
        for (v in 0..255) {
            val x = v / 255f
            while (seg < n - 2 && x > xs[seg + 1]) seg++
            val h = (xs[seg + 1] - xs[seg]).coerceAtLeast(1e-5f)
            val t = ((x - xs[seg]) / h).coerceIn(0f, 1f)
            val t2 = t * t
            val t3 = t2 * t
            val h00 = 2f * t3 - 3f * t2 + 1f
            val h10 = t3 - 2f * t2 + t
            val h01 = -2f * t3 + 3f * t2
            val h11 = t3 - t2
            val y = h00 * ys[seg] + h10 * h * tangents[seg] + h01 * ys[seg + 1] + h11 * h * tangents[seg + 1]
            lut[v] = (y.coerceIn(0f, 1f) * 255f).roundToInt().coerceIn(0, 255)
        }
        return lut
    }

    /**
     * Applies Master + per-channel R/G/B LUTs to [src] and returns the transformed bitmap.
     * When all curves are identity, returns [src] unchanged with zero allocation.
     */
    fun applyCurves(
        src: Bitmap,
        masterEncoded: String,
        redEncoded: String,
        greenEncoded: String,
        blueEncoded: String
    ): Bitmap {
        if (!hasAnyActiveCurve(masterEncoded, redEncoded, greenEncoded, blueEncoded)) {
            return src
        }
        val mLut = buildLut(decodePoints(masterEncoded))
        val rRaw = buildLut(decodePoints(redEncoded))
        val gRaw = buildLut(decodePoints(greenEncoded))
        val bRaw = buildLut(decodePoints(blueEncoded))
        // Compose channel curve -> master curve once into 3 single-lookup tables
        val rLut = IntArray(256) { mLut[rRaw[it]] }
        val gLut = IntArray(256) { mLut[gRaw[it]] }
        val bLut = IntArray(256) { mLut[bRaw[it]] }

        val w = src.width
        val h = src.height
        val out = if (src.isMutable && src.config == Bitmap.Config.ARGB_8888) {
            src
        } else {
            src.copy(Bitmap.Config.ARGB_8888, true)
        }
        val row = IntArray(w)
        for (y in 0 until h) {
            out.getPixels(row, 0, w, 0, y, w, 1)
            for (x in 0 until w) {
                val px = row[x]
                val a = px ushr 24
                if (a == 0) continue
                val r = rLut[(px shr 16) and 0xFF]
                val g = gLut[(px shr 8) and 0xFF]
                val b = bLut[px and 0xFF]
                row[x] = (a shl 24) or (r shl 16) or (g shl 8) or b
            }
            out.setPixels(row, 0, w, 0, y, w, 1)
        }
        return out
    }
}
