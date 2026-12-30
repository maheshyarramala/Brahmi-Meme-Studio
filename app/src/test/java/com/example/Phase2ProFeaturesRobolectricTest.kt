package com.example

import android.content.Context
import android.graphics.Color
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.CanvasPresets
import com.example.core.rendering.ImageRenderEngine
import com.example.core.typography.TextStylePreset
import com.example.core.typography.TextStylePresetStore
import com.example.core.video.AnimatedTextOverlayRenderer
import com.example.core.video.ExportEngine
import com.example.core.video.KeyframeEngine
import com.example.core.video.SrtSubtitleCodec
import com.example.data.local.ProjectSerializer
import com.example.domain.model.CaptionAnimationPreset
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.TextLayer
import com.example.domain.model.TextOverlayClip
import com.example.domain.model.VideoResolutionPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase2ProFeaturesRobolectricTest {

    private lateinit var context: Context
    private lateinit var renderEngine: ImageRenderEngine

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        renderEngine = ImageRenderEngine(context)
    }

    @Test
    fun textStylePresets_includeAll14ProEffectsAndRoundTripNewFlags() {
        val names = TextStylePresetStore.builtInPresets.map { it.name }.toSet()
        listOf(
            "Neon", "Metallic", "Gold", "Silver", "Fire", "Ice", "Emboss",
            "Bevel", "Retro", "Comic", "Glitch", "Outline", "Gradient", "3D Depth"
        ).forEach { expected ->
            assertTrue("Missing built-in pro text effect: $expected", names.contains(expected))
        }

        val outlinePreset = TextStylePresetStore.builtInPresets.first { it.name == "Outline" }
        assertTrue(outlinePreset.isHollow)

        val userFile = File(context.cacheDir, "phase2_user_presets.json")
        try {
            val saved = TextStylePreset.fromLayer(
                name = "Vertical Hollow",
                layer = TextLayer(
                    text = "DEMO",
                    isUnderline = true,
                    isHollow = true,
                    isVertical = true
                )
            )
            TextStylePresetStore.saveUserPresets(userFile, listOf(saved))
            val loaded = TextStylePresetStore.loadUserPresets(userFile)
            assertEquals(1, loaded.size)
            assertTrue(loaded[0].isUnderline)
            assertTrue(loaded[0].isHollow)
            assertTrue(loaded[0].isVertical)
        } finally {
            userFile.delete()
        }
    }

    @Test
    fun textLayer_underlineHollowAndVertical_persistAndRenderDistinctly() {
        val baseLayer = TextLayer(
            id = "p2_txt",
            text = "రామ TEST",
            x = 0.5f,
            y = 0.5f,
            fontSizePx = 56f,
            strokeWidthPx = 4f,
            textColorHex = 0xFFFFFFFFL,
            strokeColorHex = 0xFF00D2FFL,
            isUnderline = true,
            isHollow = true,
            isVertical = true
        )
        val doc = ImageProjectDocument(
            projectId = "phase2_txt_doc",
            canvasWidthPx = 480,
            canvasHeightPx = 480,
            backgroundColorHex = 0xFF0B0E17L,
            layers = listOf(baseLayer)
        )
        val decoded = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(doc))
        val rtLayer = decoded.layers.first() as TextLayer
        assertTrue(rtLayer.isUnderline)
        assertTrue(rtLayer.isHollow)
        assertTrue(rtLayer.isVertical)

        // Ensure vertical rendering has a taller/different pixel footprint than horizontal
        val horizDoc = doc.copy(layers = listOf(baseLayer.copy(isVertical = false, isHollow = false, isUnderline = false)))
        val bmpVert = renderEngine.renderDocumentToBitmap(doc, 320, 320, emptyList(), null, false)
        val bmpHoriz = renderEngine.renderDocumentToBitmap(horizDoc, 320, 320, emptyList(), null, false)
        var diffPixels = 0
        for (y in 0 until 320 step 4) {
            for (x in 0 until 320 step 4) {
                if (bmpVert.getPixel(x, y) != bmpHoriz.getPixel(x, y)) diffPixels++
            }
        }
        assertTrue("Vertical/hollow/underline text should render distinctly from plain horizontal", diffPixels > 30)
        bmpVert.recycle()
        bmpHoriz.recycle()
    }

    @Test
    @UnstableApi
    fun videoCaptionAnimations_shakeRotateWordByWord_andOverlayParity() {
        val shake = KeyframeEngine.evaluateCaptionPreset(CaptionAnimationPreset.SHAKE, 120L, 2000L)
        assertNotEquals(0f, shake.translateXFraction)
        assertNotEquals(0f, shake.rotationDeg)

        val spinStart = KeyframeEngine.evaluateCaptionPreset(CaptionAnimationPreset.ROTATE, 10L, 2000L)
        val spinEnd = KeyframeEngine.evaluateCaptionPreset(CaptionAnimationPreset.ROTATE, 900L, 2000L)
        assertTrue("ROTATE should spin into 0°", kotlin.math.abs(spinStart.rotationDeg) > kotlin.math.abs(spinEnd.rotationDeg))
        assertEquals(0f, spinEnd.rotationDeg, 0.1f)

        val wordEarly = KeyframeEngine.evaluateCaptionPreset(CaptionAnimationPreset.WORD_BY_WORD, 100L, 2000L)
        val wordLate = KeyframeEngine.evaluateCaptionPreset(CaptionAnimationPreset.WORD_BY_WORD, 1800L, 2000L)
        assertEquals("One", KeyframeEngine.resolveAnimatedText("One Two Three Four", wordEarly))
        assertEquals("One Two Three Four", KeyframeEngine.resolveAnimatedText("One Two Three Four", wordLate))

        val overlay = AnimatedTextOverlayRenderer(
            context = context,
            width = 320,
            height = 320,
            textClips = listOf(
                TextOverlayClip(
                    text = "Brahmi Anna Mass",
                    timelineStartMs = 0L,
                    durationMs = 2000L,
                    animationPreset = CaptionAnimationPreset.WORD_BY_WORD
                )
            ),
            customFonts = emptyList(),
            targetFps = 60
        )
        val bmp = overlay.getBitmap(200_000L)
        var alphaPixels = 0
        for (y in 0 until 320 step 4) {
            for (x in 0 until 320 step 4) {
                if (Color.alpha(bmp.getPixel(x, y)) > 0) alphaPixels++
            }
        }
        assertTrue("Word-by-word animated overlay should render visible pixels", alphaPixels > 10)
        overlay.release()
    }

    @Test
    fun srtSubtitleCodec_roundTripsMultilingualCuesAndIgnoresMalformedBlocks() {
        val raw = """
            1
            00:00:00,000 --> 00:00:02,250
            Hello Brahmi!

            bad-block-without-timestamps

            2
            00:00:03,100 --> 00:00:05,500
            ఇది మామూలు కాదు!
            क्या बात है!
        """.trimIndent()

        val parsed = SrtSubtitleCodec.parseSrt(raw)
        assertEquals(2, parsed.size)
        assertEquals(0L, parsed[0].timelineStartMs)
        assertEquals(2250L, parsed[0].durationMs)
        assertEquals("Hello Brahmi!", parsed[0].text)
        assertEquals(3100L, parsed[1].timelineStartMs)
        assertEquals(2400L, parsed[1].durationMs)
        assertTrue(parsed[1].text.contains("ఇది మామూలు కాదు!"))
        assertTrue(parsed[1].text.contains("क्या बात है!"))

        val exported = SrtSubtitleCodec.exportSrt(parsed)
        assertTrue(exported.contains("00:00:00,000 --> 00:00:02,250"))
        assertTrue(exported.contains("00:00:03,100 --> 00:00:05,500"))
        val reparsed = SrtSubtitleCodec.parseSrt(exported)
        assertEquals(2, reparsed.size)
        assertEquals(parsed[1].text, reparsed[1].text)
        assertFalse(SrtSubtitleCodec.exportSrt(emptyList()).isNotBlank())
    }

    @Test
    fun portrait3x4Preset_isRegisteredAndPreservesExportAspect() {
        val p = CanvasPresets.all.firstOrNull { it.id == "portrait_3_4" }
        assertTrue("Expected 3:4 portrait preset in CanvasPresets.all", p != null)
        assertEquals(1080, p!!.widthPx)
        assertEquals(1440, p.heightPx)
        assertEquals(1080 to 1440, ExportEngine.computeExportDimensions(1080, 1440, VideoResolutionPreset.FHD_1080P))
    }
}
