package com.example.core.video

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import java.io.File
import java.io.FileOutputStream
import kotlin.math.sqrt

/**
 * Pure offline Euclidean RGB chroma-key (green/blue/white/black screen) processor.
 * Used for both instant image PiP preview and transparent PNG export baking.
 */
object ChromaKeyProcessor {

    /**
     * Returns a new ARGB_8888 bitmap with pixels close to [keyColorHex] turned transparent.
     * [similarity] is normalized 0.05..0.85, representing distance in normalized RGB space [0..1].
     */
    fun applyChromaKey(
        source: Bitmap,
        keyColorHex: Long,
        similarity: Float,
        softness: Float = 0.08f
    ): Bitmap {
        val w = source.width
        val h = source.height
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val pixels = IntArray(w * h)
        val argbSrc = if (source.config == Bitmap.Config.ARGB_8888) {
            source
        } else {
            source.copy(Bitmap.Config.ARGB_8888, false)
        }
        argbSrc.getPixels(pixels, 0, w, 0, 0, w, h)

        val keyR = Color.red(keyColorHex.toInt()) / 255f
        val keyG = Color.green(keyColorHex.toInt()) / 255f
        val keyB = Color.blue(keyColorHex.toInt()) / 255f
        val thresh = similarity.coerceIn(0.05f, 0.85f)
        val soft = softness.coerceIn(0.01f, 0.3f)
        val outer = thresh + soft

        for (i in pixels.indices) {
            val c = pixels[i]
            val a = Color.alpha(c)
            if (a == 0) continue
            val r = Color.red(c) / 255f
            val g = Color.green(c) / 255f
            val b = Color.blue(c) / 255f
            val dr = r - keyR
            val dg = g - keyG
            val db = b - keyB
            val dist = sqrt(dr * dr + dg * dg + db * db) / 1.7320508f
            when {
                dist <= thresh -> pixels[i] = 0
                dist < outer -> {
                    val alphaFactor = ((dist - thresh) / soft).coerceIn(0f, 1f)
                    val newA = (a * alphaFactor).toInt().coerceIn(0, 255)
                    pixels[i] = Color.argb(newA, Color.red(c), Color.green(c), Color.blue(c))
                }
            }
        }
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        if (argbSrc !== source) argbSrc.recycle()
        return out
    }

    /**
     * Decodes [sourcePath], applies chroma key, and writes a transparent PNG to [outFile].
     */
    fun exportKeyedPng(
        sourcePath: String,
        keyColorHex: Long,
        similarity: Float,
        outFile: File,
        maxDim: Int = 1080
    ): File? {
        return runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(sourcePath, bounds)
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / sample > maxDim * 2) {
                sample *= 2
            }
            val src = BitmapFactory.decodeFile(
                sourcePath,
                BitmapFactory.Options().apply { inSampleSize = sample }
            ) ?: return null
            val keyed = applyChromaKey(src, keyColorHex, similarity)
            src.recycle()
            FileOutputStream(outFile).use { out ->
                keyed.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            keyed.recycle()
            outFile
        }.getOrNull()
    }

    /**
     * Fast downsample-and-upsample blur helper for API < 31 blurred video backdrop fill.
     */
    fun fastBoxBlur(source: Bitmap, downscale: Int = 12): Bitmap {
        val factor = downscale.coerceIn(4, 32)
        val sw = (source.width / factor).coerceAtLeast(8)
        val sh = (source.height / factor).coerceAtLeast(8)
        val small = Bitmap.createScaledBitmap(source, sw, sh, true)
        val blurred = Bitmap.createScaledBitmap(small, source.width.coerceAtLeast(16), source.height.coerceAtLeast(16), true)
        if (small !== source && small !== blurred) small.recycle()
        return blurred
    }
}
