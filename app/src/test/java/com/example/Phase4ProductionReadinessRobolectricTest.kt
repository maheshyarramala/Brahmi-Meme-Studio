package com.example

import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioFormat
import com.example.core.rendering.CloneStampEngine
import com.example.core.rendering.CurvePoint
import com.example.core.rendering.ImageRenderEngine
import com.example.core.rendering.RgbCurvesEngine
import com.example.core.video.ReverseVideoEngine
import com.example.data.local.ProjectSerializer
import com.example.domain.model.ImageAdjustments
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.TextLayer
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode
import kotlinx.coroutines.runBlocking
import java.io.File
import kotlin.io.path.createTempDirectory

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase4ProductionReadinessRobolectricTest {

    @Test
    fun reverseVideoEngine_timestampsAreStrictlyDescendingAndBounded() {
        assertTrue(ReverseVideoEngine.isDurationSafeForOfflineReverse(5_000L))
        assertTrue(ReverseVideoEngine.isDurationSafeForOfflineReverse(60_000L))
        assertFalse(ReverseVideoEngine.isDurationSafeForOfflineReverse(100L))
        assertFalse(ReverseVideoEngine.isDurationSafeForOfflineReverse(65_000L))

        val ts = ReverseVideoEngine.computeReversedTimestampsUs(trimStartMs = 1_000L, trimEndMs = 3_000L, fps = 24)
        assertTrue("Expected ~48 frames for 2s at 24fps, got ${ts.size}", ts.size in 46..50)
        assertEquals(3_000_000L, ts.first())
        for (i in 1 until ts.size) {
            assertTrue("Timestamps must strictly decrease at $i", ts[i] <= ts[i - 1])
            assertTrue("Timestamps must stay inside clip trim bounds", ts[i] in 1_000_000L..3_000_000L)
        }
    }

    @Test
    fun reverseVideoEngine_safeDimensionsAndStorageEstimatesAreEvenAndPositive() {
        val (w1, h1) = ReverseVideoEngine.computeSafeDimensions(1920, 1080, 720)
        assertEquals(720, w1)
        assertEquals(0, w1 % 2)
        assertEquals(0, h1 % 2)
        assertTrue(h1 in 404..406)

        val (w2, h2) = ReverseVideoEngine.computeSafeDimensions(401, 703, 720)
        assertEquals(0, w2 % 2)
        assertEquals(0, h2 % 2)

        val mutedBytes = ReverseVideoEngine.estimateRequiredBytes(w1, h1, 10_000L, 24, reverseAudio = false)
        val audioBytes = ReverseVideoEngine.estimateRequiredBytes(w1, h1, 10_000L, 24, reverseAudio = true)
        assertTrue(mutedBytes > 0L)
        assertTrue(audioBytes > mutedBytes)
    }

    @Test
    fun reverseVideoEngine_reversesStereoPcm16PreservingChannelPairs() {
        val tmp = createTempDirectory("rev_pcm_test").toFile()
        try {
            val src = File(tmp, "src.pcm")
            val dst = File(tmp, "dst.pcm")
            // 4 stereo frames (L,R each 16-bit = 4 bytes per frame)
            val input = byteArrayOf(
                1, 0, 10, 0, // frame 0: L=1, R=10
                2, 0, 20, 0, // frame 1: L=2, R=20
                3, 0, 30, 0, // frame 2: L=3, R=30
                4, 0, 40, 0  // frame 3: L=4, R=40
            )
            src.writeBytes(input)
            assertTrue(ReverseVideoEngine.reversePcm16File(src, dst, channels = 2))
            val expected = byteArrayOf(
                4, 0, 40, 0, // frame 3 first, L/R intact
                3, 0, 30, 0,
                2, 0, 20, 0,
                1, 0, 10, 0
            )
            assertArrayEquals(expected, dst.readBytes())
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun reverseVideoEngine_yuvConversionsProduceValidLuminanceRanges() {
        val w = 4
        val h = 4
        val argb = IntArray(w * h) { idx ->
            if (idx < 8) Color.WHITE else Color.BLACK
        }
        val nv12 = ByteArray(w * h * 3 / 2)
        val i420 = ByteArray(w * h * 3 / 2)
        ReverseVideoEngine.argbToNv12(argb, w, h, nv12)
        ReverseVideoEngine.argbToI420(argb, w, h, i420)

        val whiteY = nv12[0].toInt() and 0xFF
        val blackY = nv12[15].toInt() and 0xFF
        assertTrue("White luminance should be high (got $whiteY)", whiteY >= 220)
        assertTrue("Black luminance should be low (got $blackY)", blackY <= 25)
        assertEquals(whiteY, i420[0].toInt() and 0xFF)
        assertEquals(blackY, i420[15].toInt() and 0xFF)
    }

    @Test
    fun legacyPrePhase2ProjectJson_decodesSafelyWithDefaultNewFields() {
        val legacyJson = """
            {
              "schemaVersion": 1,
              "projectId": "legacy_001",
              "title": "Pre Phase 2 Meme",
              "canvasWidthPx": 1080,
              "canvasHeightPx": 1080,
              "baseAdjustments": {
                "brightness": 0.12,
                "contrast": 1.1
              },
              "layers": [
                {
                  "id": "txt_legacy",
                  "layerType": "TEXT",
                  "name": "Headline",
                  "text": "నమస్కారం Brahmi",
                  "x": 0.5,
                  "y": 0.2,
                  "fontId": "noto_sans_telugu"
                }
              ]
            }
        """.trimIndent()

        val decoded = ProjectSerializer.decodeImageProject(legacyJson)
        assertEquals("legacy_001", decoded.projectId)
        assertEquals("Pre Phase 2 Meme", decoded.title)
        assertEquals("", decoded.baseAdjustments.curvesMaster)
        assertEquals("", decoded.baseAdjustments.curvesRed)
        assertEquals(1, decoded.layers.size)
        val txt = decoded.layers.first() as TextLayer
        assertEquals("నమస్కారం Brahmi", txt.text)
        assertFalse(txt.isUnderline)
        assertFalse(txt.isHollow)
        assertFalse(txt.isVertical)
        assertNull(txt.groupId)
    }

    @Test
    fun renderEngine_duotonePlusCurvesExportsValidPngWithoutCrashOrLeak() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val tmp = createTempDirectory("p4_export_test").toFile()
        try {
            val baseFile = File(tmp, "base.png")
            val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply {
                eraseColor(Color.rgb(120, 140, 180))
            }
            baseFile.outputStream().use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()

            val doc = ImageProjectDocument(
                title = "Combo Effects",
                canvasWidthPx = 256,
                canvasHeightPx = 256,
                baseImagePath = baseFile.absolutePath,
                baseAdjustments = ImageAdjustments(
                    duotoneEnabled = true,
                    duotoneDarkHex = 0xFF1A0933L,
                    duotoneLightHex = 0xFFFFD43BL,
                    curvesMaster = RgbCurvesEngine.encodePoints(
                        listOf(CurvePoint(0f, 0f), CurvePoint(0.5f, 0.72f), CurvePoint(1f, 1f))
                    )
                ),
                layers = listOf(TextLayer(text = "TEST", x = 0.5f, y = 0.5f))
            )

            val outPng = File(tmp, "out.png")
            val outJpg = File(tmp, "out.jpg")
            val engine = ImageRenderEngine(context)
            engine.exportToFile(doc, outPng, ImageExportFormat.PNG, 100, emptyList())
            engine.exportToFile(doc, outJpg, ImageExportFormat.JPG, 90, emptyList())

            assertTrue(outPng.exists() && outPng.length() > 500L)
            assertTrue(outJpg.exists() && outJpg.length() > 500L)
        } finally {
            tmp.deleteRecursively()
        }
    }

    @Test
    fun cloneStamp_handlesSinglePointWithoutCrashAndLeavesBaseUnchanged() {
        val base = Bitmap.createBitmap(32, 32, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.rgb(30, 60, 90))
        }
        val out = CloneStampEngine.applyCloneStroke(
            base = base,
            strokePointsNorm = listOf(0.5f to 0.5f),
            params = CloneStampEngine.CloneParams(sourceXNorm = 0.2f, sourceYNorm = 0.2f, radiusFraction = 0.1f)
        )
        assertEquals(32, out.width)
        assertEquals(32, out.height)
        assertEquals(Color.rgb(30, 60, 90), base.getPixel(16, 16))
        base.recycle()
        out.recycle()
    }

    @Test
    fun reverseVideoEngine_pcm16GuardRejectsFloatAnd8BitEncodings() {
        assertTrue(ReverseVideoEngine.isPcm16Encoding(AudioFormat.ENCODING_PCM_16BIT))
        assertFalse(ReverseVideoEngine.isPcm16Encoding(AudioFormat.ENCODING_PCM_FLOAT))
        assertFalse(ReverseVideoEngine.isPcm16Encoding(AudioFormat.ENCODING_PCM_8BIT))
        assertFalse(ReverseVideoEngine.isPcm16Encoding(AudioFormat.ENCODING_INVALID))
    }
}
