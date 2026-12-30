package com.example

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.media3.common.util.UnstableApi
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.CanvasPresets
import com.example.core.cutout.CutoutEngine
import com.example.core.generator.BreakingNewsConfig
import com.example.core.generator.FakeChatConfig
import com.example.core.generator.MemeFormatEngine
import com.example.core.generator.PollCardConfig
import com.example.core.generator.QuoteCardConfig
import com.example.core.generator.SocialPostConfig
import com.example.core.generator.SplitCardConfig
import com.example.core.rendering.CollageRenderEngine
import com.example.core.rendering.ImageRenderEngine
import com.example.core.storage.AppPreferences
import com.example.core.storage.MediaFileManager
import com.example.core.typography.FontCatalog
import com.example.core.video.AnimatedTextOverlayRenderer
import com.example.core.video.ExportEngine
import com.example.data.local.AppDatabase
import com.example.data.local.ProjectEntity
import com.example.data.local.StickerCatalogData
import com.example.data.local.TemplateCatalogData
import com.example.domain.model.AppFont
import com.example.domain.model.CollageCaption
import com.example.domain.model.CollageCell
import com.example.domain.model.CollageProjectDocument
import com.example.domain.model.FontCategory
import com.example.domain.model.FontScript
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.ProjectType
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.TextAlignMode
import com.example.domain.model.TextLayer
import com.example.domain.model.TextOverlayClip
import com.example.domain.model.VideoResolutionPreset
import com.example.domain.repository.ExportHistoryRepository
import com.example.domain.repository.FontRepository
import com.example.domain.repository.ProjectRepository
import com.example.domain.repository.TemplateRepository
import com.example.feature.imageeditor.ImageEditorViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class Phase1StabilityRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var projectRepository: ProjectRepository
    private lateinit var fontRepository: FontRepository
    private lateinit var renderEngine: ImageRenderEngine

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        projectRepository = ProjectRepository(db.projectDao())
        fontRepository = FontRepository(db.customFontDao())
        renderEngine = ImageRenderEngine(context)
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun textRendering_multilingualRotationsStylesAndExports_matchDimensions() {
        val doc = ImageProjectDocument(
            projectId = "phase1_text_parity",
            title = "Text Parity",
            canvasPresetId = CanvasPresets.INSTAGRAM_SQUARE.id,
            canvasWidthPx = 640,
            canvasHeightPx = 640,
            backgroundColorHex = 0xFF101828,
            layers = listOf(
                TextLayer(
                    name = "English 0",
                    text = "HELLO\nBRAHMI STUDIO",
                    x = 0.5f, y = 0.18f, rotationDeg = 0f,
                    fontSizePx = 42f, strokeWidthPx = 4f, shadowEnabled = true,
                    gradientEnabled = true, gradientEndColorHex = 0xFF00D2FF,
                    alignment = TextAlignMode.CENTER
                ),
                TextLayer(
                    name = "Telugu 90",
                    text = "ఎలా ఉన్నావు అన్నా",
                    x = 0.22f, y = 0.55f, rotationDeg = 90f,
                    fontSizePx = 36f, strokeWidthPx = 3f, shadowEnabled = true,
                    maxWidthFraction = 0.05f // Narrow box must not crash or collapse
                ),
                TextLayer(
                    name = "Hindi -90",
                    text = "आज का मूड मस्त है",
                    x = 0.78f, y = 0.55f, rotationDeg = -90f,
                    fontSizePx = 36f, strokeWidthPx = 3f
                ),
                TextLayer(
                    name = "Curved 180",
                    text = "CURVED MEME",
                    x = 0.5f, y = 0.82f, rotationDeg = 180f,
                    curveDeg = 45f, fontSizePx = 34f, strokeWidthPx = 2f
                )
            )
        )

        val preview = renderEngine.renderDocumentToBitmap(doc, 640, 640, emptyList(), null, false)
        assertEquals(640, preview.width)
        assertEquals(640, preview.height)
        var nonBgPixels = 0
        for (y in 0 until preview.height step 4) {
            for (x in 0 until preview.width step 4) {
                if (preview.getPixel(x, y) != 0xFF101828.toInt()) nonBgPixels++
            }
        }
        assertTrue("Expected rendered multilingual text pixels", nonBgPixels > 80)
        preview.recycle()

        val tempDir = File(context.cacheDir, "phase1_exports").apply { mkdirs() }
        try {
            runBlocking {
                listOf(ImageExportFormat.PNG, ImageExportFormat.JPG, ImageExportFormat.WEBP).forEach { fmt ->
                    val out = File(tempDir, "test.${fmt.extension}")
                    renderEngine.exportToFile(doc, out, fmt, 90, emptyList())
                    assertTrue("${fmt.label} export must exist", out.exists())
                    assertTrue("${fmt.label} export must be non-empty", out.length() > 500L)
                }
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun selectLayerAt_respectsRotationResizedDimensionsAndLocks() {
        val vm = ImageEditorViewModel(
            projectRepository = projectRepository,
            templateRepository = TemplateRepository(db.userTemplateDao()),
            exportHistoryRepository = ExportHistoryRepository(db.exportHistoryDao()),
            renderEngine = renderEngine,
            mediaFileManager = MediaFileManager(context),
            preferences = AppPreferences(context)
        )
        val rotatedShape = ShapeLayer(
            id = "shape_rot",
            name = "Rotated Bar",
            kind = ShapeKind.RECTANGLE,
            x = 0.5f,
            y = 0.5f,
            rotationDeg = 90f,
            widthFraction = 0.60f,
            heightFraction = 0.14f,
            isLocked = false
        )
        val lockedTop = TextLayer(
            id = "locked_text",
            name = "Locked",
            text = "LOCKED",
            x = 0.5f,
            y = 0.5f,
            isLocked = true
        )
        vm.loadDocument(
            ImageProjectDocument(
                projectId = "hit_test_doc",
                canvasWidthPx = 1080,
                canvasHeightPx = 1080,
                layers = listOf(rotatedShape, lockedTop)
            )
        )
        // Rotated 90°: tall vertically (y = 0.5 ± 0.30), narrow horizontally (x = 0.5 ± 0.07)
        assertEquals("shape_rot", vm.selectLayerAt(0.5f, 0.72f))
        assertNull("Tap outside narrow rotated horizontal edge must miss", vm.selectLayerAt(0.72f, 0.5f))
    }

    @Test
    fun persistence_guardsIncompleteSavesAndCorruptedDuplicate() = runBlocking {
        val validDoc = ImageProjectDocument(
            projectId = "valid_p1",
            title = "Original Title",
            canvasWidthPx = 1080,
            canvasHeightPx = 1080,
            layers = listOf(TextLayer(id = "t1", text = "EXACT POS", x = 0.33f, y = 0.71f, scale = 1.42f, rotationDeg = -18.5f, maxWidthFraction = 0.64f))
        )
        projectRepository.saveImageProject(validDoc, isAutosave = false)

        // Incomplete save must throw instead of overwriting valid record
        val rejectedBlank = runCatching { projectRepository.saveImageProject(validDoc.copy(projectId = "")) }.isFailure
        val rejectedSize = runCatching { projectRepository.saveImageProject(validDoc.copy(canvasWidthPx = 0)) }.isFailure
        assertTrue(rejectedBlank)
        assertTrue(rejectedSize)

        // Exact layer transform preserved on reload
        val reloaded = projectRepository.loadImageProject("valid_p1")
        assertNotNull(reloaded)
        val t = reloaded!!.layers.first() as TextLayer
        assertEquals(0.33f, t.x, 0.0001f)
        assertEquals(0.71f, t.y, 0.0001f)
        assertEquals(1.42f, t.scale, 0.0001f)
        assertEquals(-18.5f, t.rotationDeg, 0.0001f)
        assertEquals(0.64f, t.maxWidthFraction, 0.0001f)

        // Rename updates both entity and JSON
        projectRepository.renameProject("valid_p1", "Renamed Meme")
        assertEquals("Renamed Meme", projectRepository.loadImageProject("valid_p1")?.title)

        // Corrupted JSON duplicate must return null safely without throwing
        db.projectDao().upsertProject(
            ProjectEntity(
                id = "corrupt_p1",
                title = "Broken",
                type = ProjectType.IMAGE.name,
                canvasPresetId = "ig_square",
                widthPx = 1080,
                heightPx = 1080,
                durationMs = 0L,
                thumbnailPath = null,
                isFavorite = false,
                isAutosaved = false,
                schemaVersion = 1,
                documentJson = "{not-valid-json",
                createdAtMs = 1L,
                updatedAtMs = 1L
            )
        )
        assertNull(projectRepository.duplicateProject("corrupt_p1"))
        assertNull(projectRepository.loadImageProject("corrupt_p1"))
    }

    @Test
    fun fontCatalogAndRepository_preserveCustomMultilingualScriptsAndRejectGarbageFiles() = runBlocking {
        val custom = fontRepository.addCustomFont(
            displayName = "MyTelugu.ttf",
            filePath = "/tmp/nonexistent_font.ttf",
            supportsTelugu = true,
            supportsHindi = true
        )
        assertTrue(custom.scripts.contains(FontScript.TELUGU))
        assertTrue(custom.scripts.contains(FontScript.HINDI))

        assertEquals(
            custom.id,
            FontCatalog.pickFontIdForText(custom.id, "తెలుగు టెక్స్ట్", listOf(custom))
        )
        assertEquals(
            "noto_sans_telugu",
            FontCatalog.pickFontIdForText("anton", "తెలుగు టెక్స్ట్", listOf(custom))
        )

        val badFile = File(context.cacheDir, "fake_font.ttf")
        badFile.writeText("this is not a real font file at all")
        try {
            assertFalse(FontCatalog.isValidFontFile(badFile))
        } finally {
            badFile.delete()
        }
        val customAppFont = AppFont(
            id = "missing_custom",
            displayName = "Missing",
            familyName = "Missing",
            category = FontCategory.CUSTOM,
            scripts = setOf(FontScript.ENGLISH),
            isCustom = true
        )
        assertNotNull(FontCatalog.resolveTypeface(context, customAppFont.id, "Hi", listOf(customAppFont)))
    }

    @Test
    fun templateAndStickerCatalogs_haveUniqueEntriesAndValidDrawables() {
        val templates = TemplateCatalogData.builtInTemplates
        assertEquals(71, templates.size)
        assertEquals(templates.size, templates.map { it.id }.toSet().size)
        templates.forEach { tpl ->
            assertTrue("Template title blank for ${tpl.id}", tpl.title.isNotBlank())
            if (!tpl.previewDrawableName.isNullOrBlank()) {
                val resId = context.resources.getIdentifier(tpl.previewDrawableName, "drawable", context.packageName)
                assertTrue("Missing drawable ${tpl.previewDrawableName} for ${tpl.id}", resId != 0)
            }
            val built = tpl.buildDocument()
            assertTrue("Built doc width invalid for ${tpl.id}", built.canvasWidthPx > 0)
            assertTrue("Built doc height invalid for ${tpl.id}", built.canvasHeightPx > 0)
        }

        val stickers = StickerCatalogData.allStickers
        assertEquals(72, stickers.size)
        assertEquals(stickers.size, stickers.map { it.id }.toSet().size)
    }

    @Test
    fun collageCutoutAndMemeFormats_renderValidOutput() {
        // Collage
        val collageEngine = CollageRenderEngine(context)
        val collageDoc = CollageProjectDocument(
            projectId = "col_p1",
            title = "Test Collage",
            canvasWidthPx = 400,
            canvasHeightPx = 400,
            cells = listOf(CollageCell(id = "c0"), CollageCell(id = "c1")),
            captions = listOf(CollageCaption(text = "TEST CAPTION"))
        )
        val colBmp = collageEngine.renderCollageToBitmap(collageDoc, 400, 400)
        assertEquals(400, colBmp.width)
        assertEquals(400, colBmp.height)
        colBmp.recycle()

        // Cutout transparency + mismatched-scale restore brush + defringe
        val original = Bitmap.createBitmap(120, 120, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.RED) }
        val working = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.TRANSPARENT) }
        val restored = CutoutEngine.applyBrushStroke(
            working = working,
            original = original,
            normalizedPoints = listOf(0.5f to 0.5f),
            radiusFraction = 0.25f,
            restore = true,
            featherPx = 0f
        )
        assertTrue("Restore brush should restore opaque pixels", Color.alpha(restored.getPixel(40, 40)) > 200)
        assertEquals("Corners must remain transparent", 0, Color.alpha(restored.getPixel(2, 2)))
        val feathered = CutoutEngine.applyGlobalEdgeFeather(restored, 2f)
        val defringed = CutoutEngine.contractAndDefringe(feathered, 1)
        assertEquals(80, defringed.width)
        assertEquals(0, Color.alpha(defringed.getPixel(1, 1)))
        original.recycle(); working.recycle(); restored.recycle(); feathered.recycle(); defringed.recycle()

        // All 6 Meme Format Studio generators
        val fmtEngine = MemeFormatEngine(context)
        listOf(
            fmtEngine.renderChat(FakeChatConfig(), 360),
            fmtEngine.renderBreakingNews(BreakingNewsConfig(), 360, 360),
            fmtEngine.renderSocialPost(SocialPostConfig(), 360),
            fmtEngine.renderQuoteCard(QuoteCardConfig(), 360, 360),
            fmtEngine.renderPollCard(PollCardConfig(), 360, 360),
            fmtEngine.renderSplitCard(SplitCardConfig(), 360, 360)
        ).forEach { bmp ->
            assertTrue(bmp.width >= 300)
            assertTrue(bmp.height >= 200)
            bmp.recycle()
        }
    }

    @Test
    @UnstableApi
    fun videoExportDimensions_preserveAspectRatiosAndAnimatedOverlayRendersShadowOnly() {
        assertEquals(1080 to 1080, ExportEngine.computeExportDimensions(1080, 1080, VideoResolutionPreset.FHD_1080P))
        assertEquals(1080 to 1350, ExportEngine.computeExportDimensions(1080, 1350, VideoResolutionPreset.FHD_1080P))
        assertEquals(1920 to 1080, ExportEngine.computeExportDimensions(1920, 1080, VideoResolutionPreset.FHD_1080P))
        assertEquals(1080 to 1920, ExportEngine.computeExportDimensions(1080, 1920, VideoResolutionPreset.FHD_1080P))
        assertEquals(720 to 720, ExportEngine.computeExportDimensions(1080, 1080, VideoResolutionPreset.HD_720P))

        val overlay = AnimatedTextOverlayRenderer(
            context = context,
            width = 320,
            height = 320,
            textClips = listOf(
                TextOverlayClip(
                    text = "తెలుగు + HI + EN",
                    timelineStartMs = 0L,
                    durationMs = 2000L,
                    strokeWidthPx = 0f,
                    shadowEnabled = true
                )
            ),
            customFonts = emptyList(),
            targetFps = 60
        )
        val bmp = overlay.getBitmap(500_000L)
        assertEquals(320, bmp.width)
        assertEquals(320, bmp.height)
        var drawn = 0
        for (y in 0 until 320 step 4) {
            for (x in 0 until 320 step 4) {
                if (Color.alpha(bmp.getPixel(x, y)) > 0) drawn++
            }
        }
        assertTrue("Expected non-transparent overlay pixels", drawn > 10)
        overlay.release()
    }
}
