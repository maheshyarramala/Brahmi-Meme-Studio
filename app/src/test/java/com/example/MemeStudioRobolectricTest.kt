package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.common.CanvasPresets
import com.example.data.local.AppDatabase
import com.example.data.local.ProjectSerializer
import com.example.data.local.TemplateCatalogData
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.TextLayer
import com.example.domain.model.TrackType
import com.example.domain.model.VideoClip
import com.example.domain.model.VideoProjectDocument
import com.example.domain.repository.ProjectRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import android.graphics.Color
import androidx.media3.common.util.Size
import androidx.media3.common.util.UnstableApi
import com.example.core.audio.BuiltInSfxCatalog
import com.example.core.rendering.CollageRenderEngine
import com.example.core.rendering.ImageRenderEngine
import com.example.core.storage.AppPreferences
import com.example.core.storage.MediaFileManager
import com.example.core.storage.ProjectBackupManager
import com.example.core.typography.FontCatalog
import com.example.core.video.AnimatedTextOverlayRenderer
import com.example.core.video.CompositedOverlaySpec
import com.example.core.video.ExportEngine
import com.example.core.video.VideoCompositorBuilder
import com.example.domain.model.BrushStyle
import com.example.domain.model.CaptionAnimationPreset
import com.example.domain.model.CollageCaption
import com.example.domain.model.CollageCell
import com.example.domain.model.CollageProjectDocument
import com.example.domain.model.DrawingLayer
import com.example.domain.model.DrawingStroke
import com.example.domain.model.ExportState
import com.example.domain.model.ProjectType
import com.example.domain.model.ShapeKind
import com.example.domain.model.ShapeLayer
import com.example.domain.model.StrokePoint
import com.example.domain.model.TemplateCategory
import com.example.domain.model.TextOverlayClip
import com.example.domain.repository.TemplateRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class MemeStudioRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: AppDatabase
    private lateinit var repo: ProjectRepository

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repo = ProjectRepository(db.projectDao())
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun appName_isBrahmiMemeStudio() {
        assertEquals("Brahmi Meme Studio", context.getString(R.string.app_name))
        assertEquals("BRAHMI MEME STUDIO", context.getString(R.string.app_name_upper))
        val fileManager = MediaFileManager(context)
        val exportFile = fileManager.createExportFile("My Reel", "mp4")
        assertTrue("Expected brahmi_ prefix, got ${exportFile.name}", exportFile.name.startsWith("brahmi_"))
        assertTrue(exportFile.name.endsWith(".mp4"))
    }

    @Test
    fun bundledAssets_fontsAndDbNamePreserved() {
        assertEquals("meme_studio_offline.db", AppDatabase.DB_NAME)
        assertTrue("Expected >= 12 bundled fonts", FontCatalog.bundledFonts.size >= 12)
        assertTrue(FontCatalog.bundledFonts.any { it.id == "noto_sans_telugu" })
        assertTrue(FontCatalog.bundledFonts.any { it.id == "noto_sans_devanagari" })
    }

    @Test
    fun videoCompositorBuilder_respectsOutputSizeAndTimestampWindow() {
        val clip = VideoClip(
            id = "pip1",
            mediaPath = "/tmp/pip.mp4",
            displayName = "PiP",
            sourceDurationMs = 5_000L,
            trimStartMs = 0L,
            trimEndMs = 5_000L,
            timelineStartMs = 2_000L,
            pipX = 0.75f,
            pipY = 0.25f,
            pipScale = 0.5f,
            opacity = 0.8f
        )
        val compositor = VideoCompositorBuilder(
            outputWidth = 1080,
            outputHeight = 1920,
            overlays = listOf(CompositedOverlaySpec(inputId = 1, clip = clip))
        )
        assertEquals(Size(1080, 1920), compositor.getOutputSize(emptyList()))

        // Before clip start: hidden
        val hiddenBefore = compositor.getOverlaySettings(inputId = 1, presentationTimeUs = 1_000_000L)
        assertEquals(0f, hiddenBefore.alphaScale, 0.001f)

        // Inside clip window: visible with NDC anchor and scale
        val visible = compositor.getOverlaySettings(inputId = 1, presentationTimeUs = 3_000_000L)
        assertEquals(0.8f, visible.alphaScale, 0.05f)
        assertEquals(0.5f, visible.backgroundFrameAnchor.first, 0.02f)
        assertEquals(0.5f, visible.backgroundFrameAnchor.second, 0.02f)
        assertEquals(0.5f, visible.scale.first, 0.02f)

        // After clip end: hidden
        val hiddenAfter = compositor.getOverlaySettings(inputId = 1, presentationTimeUs = 8_000_000L)
        assertEquals(0f, hiddenAfter.alphaScale, 0.001f)
    }

    @Test
    fun animatedTextOverlayRenderer_gatesByTimestampAndReleasesCleanly() {
        val tc = TextOverlayClip(
            id = "t1",
            text = "BRAHMI",
            timelineStartMs = 1_000L,
            durationMs = 2_000L,
            animationPreset = CaptionAnimationPreset.FADE,
            backgroundColorHex = 0xCC000000
        )
        val renderer = AnimatedTextOverlayRenderer(
            context = context,
            width = 360,
            height = 360,
            textClips = listOf(tc),
            customFonts = emptyList()
        )
        val beforeBmp = renderer.getBitmap(0L)
        assertEquals(360, beforeBmp.width)
        assertEquals(Color.TRANSPARENT, beforeBmp.getPixel(180, 180))

        val activeBmp = renderer.getBitmap(2_000_000L)
        assertTrue(!activeBmp.isRecycled)

        val afterBmp = renderer.getBitmap(4_000_000L)
        assertEquals(Color.TRANSPARENT, afterBmp.getPixel(180, 180))

        renderer.release()
    }

    @Test
    fun projectSerializer_roundTripsImageAndVideoProjects() {
        val imgDoc = TemplateCatalogData.builtInTemplates.first { it.languageHint == "TE" }.buildDocument()
        val encodedImg = ProjectSerializer.encodeImageProject(imgDoc)
        val decodedImg = ProjectSerializer.decodeImageProject(encodedImg)
        assertEquals(imgDoc.title, decodedImg.title)
        assertEquals(imgDoc.layers.size, decodedImg.layers.size)
        assertEquals(imgDoc.canvasWidthPx, decodedImg.canvasWidthPx)

        val vidDoc = VideoProjectDocument(
            title = "Test Reel",
            canvasPresetId = CanvasPresets.INSTAGRAM_REELS.id,
            tracks = VideoProjectDocument.defaultTracks().map { t ->
                if (t.type == TrackType.MAIN_VIDEO) {
                    t.copy(videoClips = listOf(VideoClip(mediaPath = "/tmp/a.mp4", displayName = "Clip A", sourceDurationMs = 5000L)))
                } else t
            }
        )
        val encodedVid = ProjectSerializer.encodeVideoProject(vidDoc)
        val decodedVid = ProjectSerializer.decodeVideoProject(encodedVid)
        assertEquals(vidDoc.title, decodedVid.title)
        assertEquals(1, decodedVid.tracks.first { it.type == TrackType.MAIN_VIDEO }.videoClips.size)
    }

    @Test
    fun roomPersistence_saveRecoverRenameDuplicateFavoriteAndDelete() = runBlocking {
        val doc = ImageProjectDocument(
            projectId = "test_img_1",
            title = "My First Meme",
            layers = listOf(TextLayer(text = "TEST", fontId = "anton"))
        )
        repo.saveImageProject(doc, isAutosave = true)

        val autosaved = repo.getLatestAutosaved()
        assertNotNull(autosaved)
        assertEquals("My First Meme", autosaved?.title)

        repo.renameProject("test_img_1", "Updated Meme")
        val loaded = repo.loadImageProject("test_img_1")
        assertEquals("Updated Meme", loaded?.title)

        repo.toggleFavorite("test_img_1", false)
        assertTrue(repo.observeFavoriteProjects().first().any { it.id == "test_img_1" })

        val copyId = repo.duplicateProject("test_img_1")
        assertNotNull(copyId)
        assertEquals(2, repo.observeAllProjects().first().size)

        repo.deleteProject("test_img_1")
        assertEquals(1, repo.observeAllProjects().first().size)
    }

    @Test
    fun imageRenderEngine_rendersAndExportsValidFile() = runBlocking {
        val engine = com.example.core.rendering.ImageRenderEngine(context)
        val doc = TemplateCatalogData.builtInTemplates.first().buildDocument()
        val bmp = engine.renderDocumentToBitmap(doc, 360, 360)
        assertEquals(360, bmp.width)
        assertEquals(360, bmp.height)
        bmp.recycle()

        val outFile = File(context.cacheDir, "test_export.png")
        engine.exportToFile(doc.copy(canvasWidthPx = 400, canvasHeightPx = 400), outFile, ImageExportFormat.PNG, 90)
        assertTrue(outFile.exists() && outFile.length() > 100L)
        outFile.delete()
        Unit
    }

    @Test
    fun batchH_templateRepositoryEmits64ImmediatelyAndSavesPersonalTemplate() = runBlocking {
        val tplRepo = TemplateRepository(db.userTemplateDao())
        val initial = tplRepo.observeAllTemplates().first()
        assertEquals(71, initial.size)

        val customDoc = ImageProjectDocument(
            title = "My Saved Brahmi Template",
            layers = listOf(TextLayer(text = "CUSTOM"))
        )
        tplRepo.savePersonalTemplate("My Saved Brahmi Template", TemplateCategory.SOCIAL_MEDIA, customDoc)
        val afterSave = tplRepo.observeAllTemplates().first { it.size > 71 }
        assertEquals(72, afterSave.size)
        val savedTpl = afterSave.firstOrNull { it.isUserTemplate && it.title == "My Saved Brahmi Template" }
        assertNotNull(savedTpl)

        tplRepo.deletePersonalTemplate(savedTpl!!.id)
        val afterDelete = tplRepo.observeAllTemplates().first { list -> list.none { it.id == savedTpl.id } }
        assertEquals(71, afterDelete.size)
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun creatorStyleTemplates_all7SerializeDeserializeAndRender() {
        val styles = TemplateCatalogData.builtInTemplates.filter { it.category == TemplateCategory.CREATOR_STYLES }
        assertEquals(7, styles.size)
        val engine = com.example.core.rendering.ImageRenderEngine(context)
        styles.forEach { tpl ->
            val doc = tpl.buildDocument()
            assertTrue("Template ${tpl.id} must have editable layers", doc.layers.isNotEmpty())
            assertTrue("Template ${tpl.id} must have tappable photoSlots", doc.photoSlots.isNotEmpty())
            val encoded = ProjectSerializer.encodeImageProject(doc)
            val decoded = ProjectSerializer.decodeImageProject(encoded)
            assertEquals(doc.title, decoded.title)
            assertEquals(doc.layers.size, decoded.layers.size)
            assertEquals(doc.photoSlots.size, decoded.photoSlots.size)
            assertEquals(doc.headerBarHeightFraction, decoded.headerBarHeightFraction, 0.001f)
            assertEquals(doc.basePanelSplitColors, decoded.basePanelSplitColors)
            val outW = 360
            val outH = (360f * doc.canvasHeightPx / doc.canvasWidthPx.coerceAtLeast(1)).toInt().coerceAtLeast(180)
            val bmp = engine.renderDocumentToBitmap(decoded, outW, outH)
            assertEquals(outW, bmp.width)
            assertEquals(outH, bmp.height)
            bmp.recycle()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun templatePhotoSlots_roundTripRenderAndExcludeGuidesOnExport() {
        // 1. Legacy JSON missing "photoSlots" decodes cleanly to emptyList
        val legacyJson = """{"title":"Legacy","canvasWidthPx":200,"canvasHeightPx":200,"layers":[]}"""
        val legacyDecoded = ProjectSerializer.decodeImageProject(legacyJson)
        assertTrue(legacyDecoded.photoSlots.isEmpty())

        // 2. Write a solid red PNG to fill the top slot
        val redFile = File(context.cacheDir, "slot_red_test.png")
        val redBmp = android.graphics.Bitmap.createBitmap(120, 120, android.graphics.Bitmap.Config.ARGB_8888)
        redBmp.eraseColor(android.graphics.Color.rgb(220, 30, 30))
        redFile.outputStream().use { redBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        redBmp.recycle()

        try {
            val doc = ImageProjectDocument(
                title = "Slot Test",
                canvasWidthPx = 400,
                canvasHeightPx = 400,
                backgroundColorHex = 0xFF101018L,
                photoSlots = listOf(
                    com.example.domain.model.TemplatePhotoSlot(
                        id = "top",
                        label = "Top Scene",
                        left = 0f,
                        top = 0f,
                        right = 1f,
                        bottom = 0.5f,
                        placeholderColorHex = 0xFF202030L,
                        imagePath = redFile.absolutePath,
                        zoom = 1.4f,
                        panX = 0.25f,
                        panY = -0.15f
                    ),
                    com.example.domain.model.TemplatePhotoSlot(
                        id = "bottom",
                        label = "Bottom Scene",
                        left = 0f,
                        top = 0.5f,
                        right = 1f,
                        bottom = 1f,
                        placeholderColorHex = 0xFF202030L
                    )
                )
            )

            // 3. Round-trip preserves imagePath, zoom, panX, panY
            val decoded = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(doc))
            assertEquals(2, decoded.photoSlots.size)
            assertEquals(redFile.absolutePath, decoded.photoSlots[0].imagePath)
            assertEquals(1.4f, decoded.photoSlots[0].zoom, 0.01f)
            assertEquals(0.25f, decoded.photoSlots[0].panX, 0.01f)
            assertEquals(-0.15f, decoded.photoSlots[0].panY, 0.01f)
            org.junit.Assert.assertNull(decoded.photoSlots[1].imagePath)

            val engine = ImageRenderEngine(context)

            // 4. Export render (drawSlotPlaceholders = false) has red top slot and dark bottom slot with NO cyan guides
            val exportBmp = engine.renderDocumentToBitmap(decoded, 400, 400, drawSlotPlaceholders = false)
            val topPx = exportBmp.getPixel(200, 100)
            assertTrue("Expected red inside filled top slot, got ${Integer.toHexString(topPx)}", android.graphics.Color.red(topPx) > 180 && android.graphics.Color.green(topPx) < 80)

            var cyanInExport = 0
            for (y in 204 until 396 step 2) {
                for (x in 4 until 396 step 2) {
                    val px = exportBmp.getPixel(x, y)
                    if (android.graphics.Color.blue(px) > 150 && android.graphics.Color.green(px) > 110 && android.graphics.Color.red(px) < 100) {
                        cyanInExport++
                    }
                }
            }
            assertEquals("Export render must not contain cyan empty-slot guides", 0, cyanInExport)
            exportBmp.recycle()

            // 5. Editor preview render (drawSlotPlaceholders = true) draws cyan dashed guides in the empty bottom slot
            val previewBmp = engine.renderDocumentToBitmap(decoded, 400, 400, drawSlotPlaceholders = true)
            var cyanInPreview = 0
            for (y in 204 until 396 step 2) {
                for (x in 4 until 396 step 2) {
                    val px = previewBmp.getPixel(x, y)
                    if (android.graphics.Color.blue(px) > 120 && android.graphics.Color.green(px) > 90 && android.graphics.Color.red(px) < 100) {
                        cyanInPreview++
                    }
                }
            }
            assertTrue("Expected cyan dashed guide pixels in empty slot preview, got $cyanInPreview", cyanInPreview > 10)
            previewBmp.recycle()
        } finally {
            redFile.delete()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun watermarkBadge_storeRoundTripsAndAllStylesRenderTransparentPng() {
        val cfgFile = File(context.cacheDir, "wm_cfg_test.json")
        val presetsFile = File(context.cacheDir, "wm_presets_test.json")
        val pngFile = File(context.cacheDir, "wm_badge_test.png")
        try {
            // Fallback handle formatting when file doesn't exist
            val fallback = com.example.core.watermark.WatermarkBadgeStore.loadDefault(cfgFile, fallbackHandle = "brahmimemes")
            assertEquals("@brahmimemes", fallback.formattedHandle)

            val custom = com.example.core.watermark.WatermarkBadgeConfig(
                id = "wm_custom_1",
                name = "Test Ribbon",
                handle = "TeluguLaughs",
                style = com.example.core.watermark.WatermarkStyle.ANGLED_RIBBON,
                icons = listOf(
                    com.example.core.watermark.SocialBadgeIcon.INSTA,
                    com.example.core.watermark.SocialBadgeIcon.YOUTUBE
                ),
                bgColorHex = 0xF00B0E17L,
                accentColorHex = 0xFFCC2020L,
                tiltDeg = -7f,
                opacity = 0.9f,
                scale = 1.2f,
                anchor = com.example.core.watermark.WatermarkAnchor.TOP_RIGHT
            )
            com.example.core.watermark.WatermarkBadgeStore.saveDefault(cfgFile, custom)
            val loaded = com.example.core.watermark.WatermarkBadgeStore.loadDefault(cfgFile)
            assertEquals("@TeluguLaughs", loaded.formattedHandle)
            assertEquals(com.example.core.watermark.WatermarkStyle.ANGLED_RIBBON, loaded.style)
            assertEquals(2, loaded.icons.size)
            assertEquals(-7f, loaded.tiltDeg, 0.01f)
            assertEquals(com.example.core.watermark.WatermarkAnchor.TOP_RIGHT, loaded.anchor)

            com.example.core.watermark.WatermarkBadgeStore.savePresets(presetsFile, listOf(custom))
            val loadedPresets = com.example.core.watermark.WatermarkBadgeStore.loadPresets(presetsFile)
            assertEquals(1, loadedPresets.size)
            assertEquals("Test Ribbon", loadedPresets[0].name)

            // Render every style and confirm non-empty opaque badge pixels + transparent corners
            com.example.core.watermark.WatermarkStyle.entries.forEach { style ->
                val bmp = com.example.core.watermark.WatermarkBadgeRenderer.renderToBitmap(
                    custom.copy(style = style),
                    targetHeightPx = 96
                )
                assertTrue("Badge width should be > 100 for $style", bmp.width > 100)
                assertTrue("Badge height should be > 50 for $style", bmp.height > 50)
                assertEquals("Outer corner must remain transparent for $style", 0, android.graphics.Color.alpha(bmp.getPixel(0, 0)))
                var opaqueCount = 0
                for (y in 0 until bmp.height step 4) {
                    for (x in 0 until bmp.width step 4) {
                        if (android.graphics.Color.alpha(bmp.getPixel(x, y)) > 180) opaqueCount++
                    }
                }
                assertTrue("Badge should contain visible pixels for $style", opaqueCount > 50)
                bmp.recycle()
            }

            // Write crisp transparent PNG file
            com.example.core.watermark.WatermarkBadgeRenderer.renderToPngFile(loaded, pngFile, targetHeightPx = 112)
            assertTrue(pngFile.exists() && pngFile.length() > 500L)
        } finally {
            cfgFile.delete()
            presetsFile.delete()
            pngFile.delete()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun imageOverlay_stickerOutlineRendersAroundCutoutAndRoundTrips() {
        // 1. Legacy JSON missing outlineWidthPx defaults cleanly to 0f
        val legacyJson = """
            {"title":"Legacy","canvasWidthPx":400,"canvasHeightPx":400,
             "layers":[{"layerType":"IMAGE","id":"ov1","name":"Cutout","imageUriOrPath":"/tmp/a.png"}]}
        """.trimIndent()
        val legacyImg = ProjectSerializer.decodeImageProject(legacyJson).layers.single() as com.example.domain.model.ImageOverlayLayer
        assertEquals(0f, legacyImg.outlineWidthPx, 0.01f)

        // 2. Build transparent PNG with a centered red circle cutout
        val cutoutFile = File(context.cacheDir, "cutout_circle_test.png")
        val cutoutBmp = android.graphics.Bitmap.createBitmap(160, 160, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(cutoutBmp)
        c.drawCircle(80f, 80f, 44f, android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.rgb(220, 30, 30)
        })
        cutoutFile.outputStream().use { cutoutBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        cutoutBmp.recycle()

        try {
            val doc = ImageProjectDocument(
                title = "Sticker Outline Test",
                canvasWidthPx = 400,
                canvasHeightPx = 400,
                backgroundColorHex = 0xFF101018L,
                layers = listOf(
                    com.example.domain.model.ImageOverlayLayer(
                        name = "Face Cutout",
                        imageUriOrPath = cutoutFile.absolutePath,
                        x = 0.5f,
                        y = 0.5f,
                        widthFraction = 0.5f,
                        cornerRadiusPx = 0f,
                        outlineWidthPx = 10f,
                        outlineColorHex = 0xFFFFFFFFL
                    )
                )
            )
            val decoded = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(doc))
            val decodedOverlay = decoded.layers.single() as com.example.domain.model.ImageOverlayLayer
            assertEquals(10f, decodedOverlay.outlineWidthPx, 0.01f)
            assertEquals(0xFFFFFFFFL, decodedOverlay.outlineColorHex)

            val rendered = ImageRenderEngine(context).renderDocumentToBitmap(decoded, 400, 400)
            // Center must be red
            val centerPx = rendered.getPixel(200, 200)
            assertTrue("Expected red cutout center", android.graphics.Color.red(centerPx) > 180 && android.graphics.Color.green(centerPx) < 80)

            // Just outside the red circle (drawW = 200, circle r = 44/160*200 = 55px) at +61px must show white outline
            val outlinePx = rendered.getPixel(261, 200)
            assertTrue(
                "Expected white die-cut outline outside circle, got #${Integer.toHexString(outlinePx)}",
                android.graphics.Color.red(outlinePx) > 200 &&
                    android.graphics.Color.green(outlinePx) > 200 &&
                    android.graphics.Color.blue(outlinePx) > 200
            )

            // Far corner of the cutout bounding box stays dark canvas background
            val cornerPx = rendered.getPixel(105, 105)
            assertTrue("Expected dark background in cutout corner", android.graphics.Color.red(cornerPx) < 40)
            rendered.recycle()
        } finally {
            cutoutFile.delete()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun filterPresets_all13GenerateDistinctThumbnailsAndEffects() {
        assertEquals(13, com.example.domain.model.ImageFilterPreset.entries.size)
        val doc = ImageProjectDocument(
            title = "Filter FX Test",
            canvasWidthPx = 200,
            canvasHeightPx = 200,
            backgroundStyle = com.example.domain.model.BackgroundStyle.SOLID,
            backgroundColorHex = 0xFF3A7BD5L // medium steel blue
        )
        val engine = ImageRenderEngine(context)
        val thumbs = engine.renderBaseFilterThumbnails(doc, thumbSizePx = 64)
        assertEquals(13, thumbs.size)

        val origPx = thumbs[com.example.domain.model.ImageFilterPreset.NONE]!!.getPixel(32, 32)
        val invertPx = thumbs[com.example.domain.model.ImageFilterPreset.INVERT]!!.getPixel(32, 32)
        val redRagePx = thumbs[com.example.domain.model.ImageFilterPreset.RED_RAGE]!!.getPixel(32, 32)

        // Invert flips low red -> high red
        assertTrue(
            "Expected INVERT to flip blue/red channels",
            android.graphics.Color.red(invertPx) > android.graphics.Color.red(origPx) + 100
        )
        // Red Rage pushes red channel significantly higher than blue
        assertTrue(
            "Expected RED_RAGE to boost red relative to original",
            android.graphics.Color.red(redRagePx) > android.graphics.Color.red(origPx)
        )
        thumbs.values.forEach { it.recycle() }
    }

    @Test
    fun batchH_collageSerializerRenderExportAndRoomCrud() = runBlocking {
        val doc = CollageProjectDocument(
            projectId = "col_test_1",
            title = "Grid Test",
            layoutId = "c4_grid",
            canvasWidthPx = 600,
            canvasHeightPx = 600,
            spacingPx = 12f,
            borderWidthPx = 16f,
            cornerRadiusPx = 20f,
            cells = List(4) { CollageCell() }
        )

        // Serializer round-trip
        val decoded = ProjectSerializer.decodeCollageProject(ProjectSerializer.encodeCollageProject(doc))
        assertEquals(doc.title, decoded.title)
        assertEquals(4, decoded.cells.size)
        assertEquals(doc.cornerRadiusPx, decoded.cornerRadiusPx, 0.1f)

        // Render & export PNG + JPG
        val collageEngine = CollageRenderEngine(context)
        val bmp = collageEngine.renderCollageToBitmap(doc, 400, 400)
        assertEquals(400, bmp.width)
        assertEquals(400, bmp.height)
        bmp.recycle()

        val pngOut = File(context.cacheDir, "col_test.png")
        val jpgOut = File(context.cacheDir, "col_test.jpg")
        collageEngine.exportToFile(doc, pngOut, ImageExportFormat.PNG, 95)
        collageEngine.exportToFile(doc, jpgOut, ImageExportFormat.JPG, 90)
        assertTrue(pngOut.exists() && pngOut.length() > 100L)
        assertTrue(jpgOut.exists() && jpgOut.length() > 100L)
        pngOut.delete()
        jpgOut.delete()

        // Room persistence CRUD
        repo.saveCollageProject(doc, isAutosave = false)
        assertEquals(ProjectType.COLLAGE, repo.observeAllProjects().first().first { it.id == "col_test_1" }.type)
        val loaded = repo.loadCollageProject("col_test_1")
        assertNotNull(loaded)
        assertEquals("Grid Test", loaded?.title)

        repo.renameProject("col_test_1", "Renamed Collage")
        assertEquals("Renamed Collage", repo.loadCollageProject("col_test_1")?.title)

        val dupId = repo.duplicateProject("col_test_1")
        assertNotNull(dupId)
        assertEquals(2, repo.observeAllProjects().first().size)
    }

    @Test
    fun batchH_imageRenderEngineExportsJpgAndWebp() = runBlocking {
        val engine = ImageRenderEngine(context)
        val doc = TemplateCatalogData.builtInTemplates.first().buildDocument().copy(
            canvasWidthPx = 400,
            canvasHeightPx = 400
        )
        val jpg = File(context.cacheDir, "test_out.jpg")
        val webp = File(context.cacheDir, "test_out.webp")
        engine.exportToFile(doc, jpg, ImageExportFormat.JPG, 88)
        engine.exportToFile(doc, webp, ImageExportFormat.WEBP, 85)
        assertTrue(jpg.exists() && jpg.length() > 100L)
        assertTrue(webp.exists() && webp.length() > 100L)
        jpg.delete()
        webp.delete()
        Unit
    }

    @Test
    fun batchH_exportEngineCancelResetsSafely() {
        val engine = ExportEngine(context, MediaFileManager(context))
        assertEquals(ExportState.Idle, engine.exportState.value)
        engine.cancelExport()
        assertEquals(ExportState.Idle, engine.exportState.value)
        engine.resetState()
        assertEquals(ExportState.Idle, engine.exportState.value)
    }

    @Test
    fun builtInSfx_writesValidWavAndWaveformPeaks() = runBlocking {
        val asset = BuiltInSfxCatalog.ensureSfxFile(context, BuiltInSfxCatalog.all.first())
        assertTrue(asset.file.exists() && asset.file.length() > 1000L)
        assertEquals(36, asset.waveformPeaks.size)
        val header = asset.file.readBytes().copyOfRange(0, 4).toString(Charsets.US_ASCII)
        assertEquals("RIFF", header)
        asset.file.delete()
        Unit
    }

    @Test
    fun drawingLayerAndCollageCaption_roundTripAndRenderCleanly() {
        val strokes = listOf(
            DrawingStroke(BrushStyle.PEN, 0xFFFFD43BL, 0.02f, listOf(StrokePoint(0.2f, 0.2f), StrokePoint(0.8f, 0.4f))),
            DrawingStroke(BrushStyle.HIGHLIGHTER, 0xFF00D2FFL, 0.03f, listOf(StrokePoint(0.1f, 0.6f), StrokePoint(0.7f, 0.6f))),
            DrawingStroke(BrushStyle.CENSOR_MOSAIC, 0xFF000000L, 0.04f, listOf(StrokePoint(0.5f, 0.5f), StrokePoint(0.55f, 0.52f)))
        )
        val imgDoc = ImageProjectDocument(
            title = "Ink Test",
            canvasPresetId = CanvasPresets.INSTAGRAM_REELS.id,
            canvasWidthPx = 540,
            canvasHeightPx = 960,
            showSafeArea = true,
            layers = listOf(DrawingLayer(strokes = strokes))
        )
        val decodedImg = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(imgDoc))
        val decodedDraw = decodedImg.layers.filterIsInstance<DrawingLayer>().single()
        assertEquals(3, decodedDraw.strokes.size)
        assertEquals(BrushStyle.CENSOR_MOSAIC, decodedDraw.strokes[2].style)

        val imgEngine = ImageRenderEngine(context)
        val bmp = imgEngine.renderDocumentToBitmap(decodedImg, 270, 480, drawSafeArea = true)
        assertEquals(270, bmp.width)
        assertEquals(480, bmp.height)
        bmp.recycle()

        val collageDoc = CollageProjectDocument(
            title = "Captioned Collage",
            captions = listOf(
                CollageCaption(
                    text = "ఇది మామూలు కాదు!",
                    fontId = "noto_sans_telugu",
                    x = 0.5f,
                    y = 0.85f,
                    bgColorHex = 0xCC0A0D16L
                )
            )
        )
        val decodedCol = ProjectSerializer.decodeCollageProject(ProjectSerializer.encodeCollageProject(collageDoc))
        assertEquals(1, decodedCol.captions.size)
        assertEquals("ఇది మామూలు కాదు!", decodedCol.captions.first().text)

        val colBmp = CollageRenderEngine(context).renderCollageToBitmap(decodedCol, 400, 400)
        assertEquals(400, colBmp.width)
        colBmp.recycle()
    }

    @Test
    fun projectBackupManager_roundTripsProjectsTemplatesAndMedia() = runBlocking {
        val thumb = File(context.cacheDir, "bk_thumb.jpg").apply { writeBytes(byteArrayOf(1, 2, 3, 4, 5)) }
        val doc = ImageProjectDocument(
            projectId = "bk_proj_1",
            title = "Backup Test Meme",
            layers = listOf(TextLayer(text = "OFFLINE ZIP"))
        )
        repo.saveImageProject(doc, thumbnailPath = thumb.absolutePath, isAutosave = false)

        val tplRepo = TemplateRepository(db.userTemplateDao())
        tplRepo.savePersonalTemplate("My Backup Tpl", TemplateCategory.SOCIAL_MEDIA, doc)

        val baos = ByteArrayOutputStream()
        val exported = ProjectBackupManager.exportBackupToStream(context, baos, db)
        assertEquals(1, exported.projectsCount)
        assertEquals(1, exported.templatesCount)
        assertEquals(1, exported.mediaFilesCount)

        // Restore into a fresh empty in-memory DB
        val targetDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val restored = ProjectBackupManager.importBackupFromStream(context, ByteArrayInputStream(baos.toByteArray()), targetDb)
            assertEquals(1, restored.projectsCount)
            assertEquals(1, restored.templatesCount)
            val restoredProj = targetDb.projectDao().getProjectById("bk_proj_1")
            assertNotNull(restoredProj)
            assertEquals("Backup Test Meme", restoredProj?.title)
            val restoredTpls = targetDb.userTemplateDao().observeUserTemplates().first()
            assertEquals(1, restoredTpls.size)
            assertEquals("My Backup Tpl", restoredTpls.first().title)
        } finally {
            targetDb.close()
            thumb.delete()
        }
    }

    @Test
    fun projectBackupManager_collectsAndRewritesNestedDocumentMediaWithoutCollision() = runBlocking {
        val dirA = File(context.cacheDir, "projA").apply { mkdirs() }
        val dirB = File(context.cacheDir, "projB").apply { mkdirs() }
        val photoA = File(dirA, "photo.jpg").apply { writeBytes(byteArrayOf(10, 20, 30)) }
        val photoB = File(dirB, "photo.jpg").apply { writeBytes(byteArrayOf(40, 50, 60, 70)) }

        val docA = ImageProjectDocument(
            projectId = "bk_nested_a",
            title = "Project A",
            baseImagePath = photoA.absolutePath,
            layers = listOf(TextLayer(text = "A"))
        )
        val docB = ImageProjectDocument(
            projectId = "bk_nested_b",
            title = "Project B",
            baseImagePath = photoB.absolutePath,
            layers = listOf(TextLayer(text = "B"))
        )
        repo.saveImageProject(docA, isAutosave = false)
        repo.saveImageProject(docB, isAutosave = false)

        val baos = ByteArrayOutputStream()
        val exported = ProjectBackupManager.exportBackupToStream(context, baos, db)
        assertEquals(2, exported.projectsCount)
        assertEquals(2, exported.mediaFilesCount)

        // Simulate restoring on a new device where original files no longer exist
        photoA.delete()
        photoB.delete()

        val targetDb = Room.inMemoryDatabaseBuilder(context, AppDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        try {
            val restored = ProjectBackupManager.importBackupFromStream(
                context,
                ByteArrayInputStream(baos.toByteArray()),
                targetDb
            )
            assertEquals(2, restored.projectsCount)
            assertEquals(2, restored.mediaFilesCount)

            val restoredA = ProjectSerializer.decodeImageProject(targetDb.projectDao().getProjectById("bk_nested_a")!!.documentJson)
            val restoredB = ProjectSerializer.decodeImageProject(targetDb.projectDao().getProjectById("bk_nested_b")!!.documentJson)

            val pathA = requireNotNull(restoredA.baseImagePath)
            val pathB = requireNotNull(restoredB.baseImagePath)
            assertTrue(File(pathA).exists())
            assertTrue(File(pathB).exists())
            assertTrue(pathA != pathB)
            assertEquals(3L, File(pathA).length())
            assertEquals(4L, File(pathB).length())
        } finally {
            targetDb.close()
            dirA.deleteRecursively()
            dirB.deleteRecursively()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun imageRenderEngine_eraserStrokeKeepsBaseBackgroundIntactAndRoundTrips() {
        val strokes = listOf(
            DrawingStroke(BrushStyle.PEN, 0xFFFF0000L, 0.06f, listOf(StrokePoint(0.2f, 0.5f), StrokePoint(0.8f, 0.5f))),
            DrawingStroke(BrushStyle.ERASER, 0xFF000000L, 0.08f, listOf(StrokePoint(0.5f, 0.5f)))
        )
        val doc = ImageProjectDocument(
            title = "Eraser Test",
            canvasWidthPx = 256,
            canvasHeightPx = 256,
            backgroundStyle = com.example.domain.model.BackgroundStyle.SOLID,
            backgroundColorHex = 0xFF102030L,
            layers = listOf(DrawingLayer(strokes = strokes))
        )
        val decoded = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(doc))
        val decodedStrokes = decoded.layers.filterIsInstance<DrawingLayer>().single().strokes
        assertEquals(2, decodedStrokes.size)
        assertEquals(BrushStyle.ERASER, decodedStrokes[1].style)

        val engine = ImageRenderEngine(context)
        val bmp = engine.renderDocumentToBitmap(decoded, 256, 256)
        try {
            // Un-erased red ink region must be bright red
            val inkPx = bmp.getPixel(70, 128)
            assertTrue("Expected red ink pixel, got #${Integer.toHexString(inkPx)}", android.graphics.Color.red(inkPx) > 200)
            // Center pixel where eraser hit must show opaque base background (0xFF102030), never transparent or red!
            val centerPx = bmp.getPixel(128, 128)
            assertEquals(255, android.graphics.Color.alpha(centerPx))
            assertTrue("Expected erased pixel to reveal background, got #${Integer.toHexString(centerPx)}", android.graphics.Color.red(centerPx) < 40)
        } finally {
            bmp.recycle()
        }
    }

    @Test
    fun videoCompositorBuilder_handlesMultipleSequentialClipsOnSameInput() {
        val clip1 = VideoClip(
            id = "pip1", mediaPath = "/tmp/p1.mp4", displayName = "PiP 1",
            sourceDurationMs = 2_000L, trimStartMs = 0L, trimEndMs = 2_000L,
            timelineStartMs = 1_000L, pipX = 0.25f, pipY = 0.25f, pipScale = 0.4f, opacity = 0.9f
        )
        val clip2 = VideoClip(
            id = "pip2", mediaPath = "/tmp/p2.mp4", displayName = "PiP 2",
            sourceDurationMs = 2_000L, trimStartMs = 0L, trimEndMs = 2_000L,
            timelineStartMs = 5_000L, pipX = 0.75f, pipY = 0.75f, pipScale = 0.6f, opacity = 0.7f
        )
        val compositor = VideoCompositorBuilder(
            outputWidth = 1080,
            outputHeight = 1920,
            overlays = listOf(
                CompositedOverlaySpec(inputId = 1, clip = clip1),
                CompositedOverlaySpec(inputId = 1, clip = clip2)
            )
        )
        // Inside gap between clip1 (1s-3s) and clip2 (5s-7s): hidden
        assertEquals(0f, compositor.getOverlaySettings(1, 4_000_000L).alphaScale, 0.001f)
        // Inside clip1
        assertEquals(0.9f, compositor.getOverlaySettings(1, 2_000_000L).alphaScale, 0.05f)
        assertEquals(0.4f, compositor.getOverlaySettings(1, 2_000_000L).scale.first, 0.02f)
        // Inside clip2
        assertEquals(0.7f, compositor.getOverlaySettings(1, 6_000_000L).alphaScale, 0.05f)
        assertEquals(0.6f, compositor.getOverlaySettings(1, 6_000_000L).scale.first, 0.02f)
    }

    @Test
    fun mediaFileManager_countsExtraDirsAndPurgesOrphanedTempFiles() {
        val mfm = MediaFileManager(context)
        val sfxFile = File(mfm.builtInSfxDir, "test_sfx.wav").apply { writeBytes(ByteArray(128)) }
        val restoredFile = File(mfm.restoredMediaDir, "test_img.jpg").apply { writeBytes(ByteArray(256)) }
        val silenceTemp = File(context.cacheDir, "silence_999.wav").apply { writeBytes(ByteArray(64)) }
        val gapTemp = File(context.cacheDir, "overlay_gap_999.png").apply { writeBytes(ByteArray(64)) }
        val freezeTemp = File(context.cacheDir, "freeze_999.jpg").apply { writeBytes(ByteArray(64)) }

        try {
            assertTrue(mfm.getAppStorageUsageBytes() >= 384L)
            mfm.clearExportCache()
            assertTrue(!silenceTemp.exists())
            assertTrue(!gapTemp.exists())
            assertTrue(!freezeTemp.exists())
        } finally {
            sfxFile.delete()
            restoredFile.delete()
            silenceTemp.delete()
            gapTemp.delete()
            freezeTemp.delete()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun upgradedEditorModels_roundTripAndRenderCleanly() {
        // 1. CropMaskShape + BubbleTailDir + LINE/ARROW/CIRCLE brushes
        val imgDoc = ImageProjectDocument(
            title = "Upgraded Image Test",
            canvasWidthPx = 256,
            canvasHeightPx = 256,
            baseAdjustments = com.example.domain.model.ImageAdjustments(
                cropMaskShape = com.example.domain.model.CropMaskShape.CIRCLE
            ),
            layers = listOf(
                com.example.domain.model.ShapeLayer(
                    kind = com.example.domain.model.ShapeKind.SPEECH_ROUND,
                    labelText = "Ayyo!",
                    tailDir = com.example.domain.model.BubbleTailDir.TOP_LEFT
                ),
                DrawingLayer(
                    strokes = listOf(
                        DrawingStroke(BrushStyle.LINE, 0xFFFF0000L, 0.02f, listOf(StrokePoint(0.1f, 0.1f), StrokePoint(0.9f, 0.2f))),
                        DrawingStroke(BrushStyle.ARROW, 0xFF00D2FFL, 0.02f, listOf(StrokePoint(0.2f, 0.8f), StrokePoint(0.8f, 0.4f))),
                        DrawingStroke(BrushStyle.CIRCLE, 0xFFFFD43BL, 0.02f, listOf(StrokePoint(0.5f, 0.5f), StrokePoint(0.75f, 0.75f)))
                    )
                )
            )
        )
        val decodedImg = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(imgDoc))
        assertEquals(com.example.domain.model.CropMaskShape.CIRCLE, decodedImg.baseAdjustments.cropMaskShape)
        val shape = decodedImg.layers.filterIsInstance<com.example.domain.model.ShapeLayer>().single()
        assertEquals(com.example.domain.model.BubbleTailDir.TOP_LEFT, shape.tailDir)
        assertEquals("Ayyo!", shape.labelText)
        val draw = decodedImg.layers.filterIsInstance<DrawingLayer>().single()
        assertEquals(listOf(BrushStyle.LINE, BrushStyle.ARROW, BrushStyle.CIRCLE), draw.strokes.map { it.style })

        val imgEngine = ImageRenderEngine(context)
        val fullBmp = imgEngine.renderDocumentToBitmap(decodedImg, 256, 256, excludedLayerId = shape.id)
        val layerBmp = imgEngine.renderSingleLayerToBitmap(decodedImg, shape, 256, 256, showSelectionBox = true)
        assertEquals(256, fullBmp.width)
        assertEquals(256, layerBmp.width)
        fullBmp.recycle()
        layerBmp.recycle()

        // 2. AudioClip.isLooping serialization
        val audioClip = com.example.domain.model.AudioClip(
            mediaPath = "/tmp/bgm.mp3",
            displayName = "BGM",
            sourceDurationMs = 3_000L,
            trimStartMs = 0L,
            trimEndMs = 3_000L,
            isLooping = true
        )
        val vidDoc = VideoProjectDocument(
            title = "Loop Test",
            tracks = VideoProjectDocument.defaultTracks().map { t ->
                if (t.type == TrackType.AUDIO) t.copy(audioClips = listOf(audioClip)) else t
            }
        )
        val decodedVid = ProjectSerializer.decodeVideoProject(ProjectSerializer.encodeVideoProject(vidDoc))
        val decodedAudio = decodedVid.tracks.first { it.type == TrackType.AUDIO }.audioClips.single()
        assertTrue(decodedAudio.isLooping)

        // 3. CollageCell brightness & filterPreset serialization + render
        val colDoc = CollageProjectDocument(
            title = "Filtered Collage",
            cells = listOf(
                CollageCell(brightness = 0.25f, filterPreset = com.example.domain.model.ImageFilterPreset.DRAMATIC),
                CollageCell(brightness = -0.15f, filterPreset = com.example.domain.model.ImageFilterPreset.NOIR)
            ),
            layoutId = "c2_h"
        )
        val decodedCol = ProjectSerializer.decodeCollageProject(ProjectSerializer.encodeCollageProject(colDoc))
        assertEquals(0.25f, decodedCol.cells[0].brightness, 0.001f)
        assertEquals(com.example.domain.model.ImageFilterPreset.DRAMATIC, decodedCol.cells[0].filterPreset)
        assertEquals(com.example.domain.model.ImageFilterPreset.NOIR, decodedCol.cells[1].filterPreset)
        val colBmp = CollageRenderEngine(context).renderCollageToBitmap(decodedCol, 256, 256)
        assertEquals(256, colBmp.width)
        colBmp.recycle()
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun batch1_pixelLabTextAndOverlayBlendModes_roundTripAndRender() {
        val overlayFile = File(context.cacheDir, "ov_blend_test.png")
        val tinyBmp = android.graphics.Bitmap.createBitmap(64, 64, android.graphics.Bitmap.Config.ARGB_8888)
        tinyBmp.eraseColor(Color.CYAN)
        java.io.FileOutputStream(overlayFile).use { tinyBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        tinyBmp.recycle()

        try {
            val straightText = TextLayer(
                text = "MASS BRAHMI",
                depth3dPx = 12f,
                depth3dColorHex = 0xFF220033L,
                reflectionEnabled = true,
                reflectionOpacity = 0.45f,
                innerShadowEnabled = true,
                innerShadowRadiusPx = 6f,
                textureImagePath = overlayFile.absolutePath,
                skewX = 0.15f,
                skewY = -0.05f
            )
            val curvedText = TextLayer(
                text = "TELUGU MEME",
                y = 0.25f,
                curveDeg = 75f,
                depth3dPx = 6f,
                strokeWidthPx = 4f
            )
            val overlayLayer = com.example.domain.model.ImageOverlayLayer(
                imageUriOrPath = overlayFile.absolutePath,
                blendMode = com.example.domain.model.BlendModeOption.MULTIPLY,
                brightness = 0.1f,
                contrast = 1.2f,
                skewX = -0.1f
            )
            val doc = ImageProjectDocument(
                title = "PixelLab Batch 1",
                canvasWidthPx = 360,
                canvasHeightPx = 360,
                layers = listOf(overlayLayer, straightText, curvedText)
            )
            val decoded = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(doc))
            val dStraight = decoded.layers[1] as TextLayer
            val dCurved = decoded.layers[2] as TextLayer
            val dOverlay = decoded.layers[0] as com.example.domain.model.ImageOverlayLayer

            assertEquals(12f, dStraight.depth3dPx, 0.01f)
            assertEquals(0xFF220033L, dStraight.depth3dColorHex)
            assertTrue(dStraight.reflectionEnabled)
            assertTrue(dStraight.innerShadowEnabled)
            assertEquals(overlayFile.absolutePath, dStraight.textureImagePath)
            assertEquals(0.15f, dStraight.skewX, 0.01f)
            assertEquals(75f, dCurved.curveDeg, 0.01f)
            assertEquals(com.example.domain.model.BlendModeOption.MULTIPLY, dOverlay.blendMode)
            assertEquals(1.2f, dOverlay.contrast, 0.01f)

            val rendered = ImageRenderEngine(context).renderDocumentToBitmap(decoded, 360, 360)
            assertEquals(360, rendered.width)
            assertEquals(360, rendered.height)
            rendered.recycle()
        } finally {
            overlayFile.delete()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun batch2_videoChromaKeyVoiceFxDuckingAndBeats_roundTripAndProcess() {
        val pipClip = VideoClip(
            id = "pip_key",
            mediaPath = "/tmp/green.png",
            displayName = "Green Screen",
            isImageClip = true,
            sourceDurationMs = 4_000L,
            trimEndMs = 4_000L,
            chromaKeyEnabled = true,
            chromaKeyColorHex = 0xFF00FF00L,
            chromaKeySimilarity = 0.32f
        )
        val voClip = com.example.domain.model.AudioClip(
            id = "vo_1",
            mediaPath = "/tmp/vo.m4a",
            displayName = "Voice-Over",
            isSfx = true,
            isVoiceOver = true,
            sourceDurationMs = 2_000L,
            trimEndMs = 2_000L,
            timelineStartMs = 1_000L,
            voiceEffect = com.example.domain.model.VoiceEffectPreset.CHIPMUNK
        )
        val musicClip = com.example.domain.model.AudioClip(
            id = "bgm_1",
            mediaPath = "/tmp/bgm.mp3",
            displayName = "BGM",
            sourceDurationMs = 6_000L,
            trimEndMs = 6_000L,
            timelineStartMs = 0L,
            voiceEffect = com.example.domain.model.VoiceEffectPreset.ECHO
        )
        val doc = VideoProjectDocument(
            title = "InShot Batch 2",
            blurredBgEnabled = true,
            autoDuckMusic = true,
            beatMarkersMs = listOf(500L, 1500L, 3000L),
            tracks = VideoProjectDocument.defaultTracks().map { t ->
                when (t.type) {
                    TrackType.OVERLAY_IMAGE -> t.copy(videoClips = listOf(pipClip))
                    TrackType.SFX -> t.copy(audioClips = listOf(voClip))
                    TrackType.AUDIO -> t.copy(audioClips = listOf(musicClip))
                    else -> t
                }
            }
        )

        val decoded = ProjectSerializer.decodeVideoProject(ProjectSerializer.encodeVideoProject(doc))
        assertTrue(decoded.blurredBgEnabled)
        assertTrue(decoded.autoDuckMusic)
        assertEquals(listOf(500L, 1500L, 3000L), decoded.beatMarkersMs)

        val dPip = decoded.tracks.first { it.type == TrackType.OVERLAY_IMAGE }.videoClips.single()
        assertTrue(dPip.chromaKeyEnabled)
        assertEquals(0xFF00FF00L, dPip.chromaKeyColorHex)
        assertEquals(0.32f, dPip.chromaKeySimilarity, 0.01f)

        val dVo = decoded.tracks.first { it.type == TrackType.SFX }.audioClips.single()
        assertTrue(dVo.isVoiceOver)
        assertEquals(com.example.domain.model.VoiceEffectPreset.CHIPMUNK, dVo.voiceEffect)

        val dBgm = decoded.tracks.first { it.type == TrackType.AUDIO }.audioClips.single()
        assertEquals(com.example.domain.model.VoiceEffectPreset.ECHO, dBgm.voiceEffect)

        // Auto-ducking math check
        val duckWindows = com.example.core.video.AudioMixingMath.collectDuckWindows(decoded)
        assertEquals(1, duckWindows.size)
        assertEquals(1.0f, com.example.core.video.AudioMixingMath.duckFactorAtTimelineMs(500L, duckWindows, true), 0.001f)
        assertEquals(0.30f, com.example.core.video.AudioMixingMath.duckFactorAtTimelineMs(1500L, duckWindows, true), 0.001f)
        assertEquals(1.0f, com.example.core.video.AudioMixingMath.duckFactorAtTimelineMs(1500L, duckWindows, false), 0.001f)

        // Chroma key bitmap check: green pixel becomes transparent, red subject pixel stays opaque
        val src = android.graphics.Bitmap.createBitmap(16, 16, android.graphics.Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.GREEN)
        src.setPixel(8, 8, Color.RED)
        val keyed = com.example.core.video.ChromaKeyProcessor.applyChromaKey(src, 0xFF00FF00L, 0.28f)
        try {
            assertEquals(0, Color.alpha(keyed.getPixel(0, 0)))
            assertEquals(255, Color.alpha(keyed.getPixel(8, 8)))
            assertTrue(Color.red(keyed.getPixel(8, 8)) > 200)
        } finally {
            src.recycle()
            keyed.recycle()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun batch3_cutoutEngine_lassoBrushFloodGlobalAndLibrary() {
        val cutoutsDir = File(context.cacheDir, "test_cutouts_${System.nanoTime()}").apply { mkdirs() }
        val base = android.graphics.Bitmap.createBitmap(100, 100, android.graphics.Bitmap.Config.ARGB_8888)
        base.eraseColor(Color.WHITE)
        val canvas = android.graphics.Canvas(base)
        val redPaint = android.graphics.Paint().apply { color = Color.RED }
        canvas.drawRect(30f, 30f, 70f, 70f, redPaint)
        // Isolated white spot inside the red square (should remain opaque on flood fill, removed on global key)
        val whitePaint = android.graphics.Paint().apply { color = Color.WHITE }
        canvas.drawRect(46f, 46f, 54f, 54f, whitePaint)

        var lassoKept: android.graphics.Bitmap? = null
        var lassoInv: android.graphics.Bitmap? = null
        var erased: android.graphics.Bitmap? = null
        var restored: android.graphics.Bitmap? = null
        var flooded: android.graphics.Bitmap? = null
        var globalKeyed: android.graphics.Bitmap? = null
        var trimmed: android.graphics.Bitmap? = null
        var mfmFile: File? = null

        try {
            // 1. Lasso cutout (keep inside + invert)
            val squarePoly = listOf(
                0.25f to 0.25f,
                0.75f to 0.25f,
                0.75f to 0.75f,
                0.25f to 0.75f
            )
            lassoKept = com.example.core.cutout.CutoutEngine.applyLassoCutout(base, squarePoly, featherPx = 0f, invert = false)
            assertEquals(0, Color.alpha(lassoKept.getPixel(5, 5)))
            assertEquals(255, Color.alpha(lassoKept.getPixel(35, 35)))

            lassoInv = com.example.core.cutout.CutoutEngine.applyLassoCutout(base, squarePoly, featherPx = 0f, invert = true)
            assertEquals(255, Color.alpha(lassoInv.getPixel(5, 5)))
            assertEquals(0, Color.alpha(lassoInv.getPixel(35, 35)))

            // 2. Erase & Restore brush strokes
            erased = com.example.core.cutout.CutoutEngine.applyBrushStroke(
                working = base,
                original = base,
                normalizedPoints = listOf(0.5f to 0.5f),
                radiusFraction = 0.08f,
                restore = false
            )
            assertEquals(0, Color.alpha(erased.getPixel(50, 50)))
            assertEquals(255, Color.alpha(erased.getPixel(5, 5)))

            restored = com.example.core.cutout.CutoutEngine.applyBrushStroke(
                working = erased,
                original = base,
                normalizedPoints = listOf(0.5f to 0.5f),
                radiusFraction = 0.08f,
                restore = true
            )
            assertEquals(255, Color.alpha(restored.getPixel(50, 50)))

            // 3. Flood erase (BFS) vs Global color key
            flooded = com.example.core.cutout.CutoutEngine.floodEraseFromPoint(
                working = base,
                normX = 0.02f,
                normY = 0.02f,
                tolerance = 0.18f,
                globalKey = false
            )
            assertEquals(0, Color.alpha(flooded.getPixel(2, 2)))
            assertEquals(255, Color.alpha(flooded.getPixel(35, 35)))
            assertEquals(255, Color.alpha(flooded.getPixel(50, 50))) // trapped white survives flood fill

            globalKeyed = com.example.core.cutout.CutoutEngine.floodEraseFromPoint(
                working = base,
                normX = 0.02f,
                normY = 0.02f,
                tolerance = 0.18f,
                globalKey = true
            )
            assertEquals(0, Color.alpha(globalKeyed.getPixel(2, 2)))
            assertEquals(255, Color.alpha(globalKeyed.getPixel(35, 35)))
            assertEquals(0, Color.alpha(globalKeyed.getPixel(50, 50))) // trapped white removed globally

            // 4. Trim transparent bounds + save/list/delete cutout library
            trimmed = com.example.core.cutout.CutoutEngine.trimTransparentBounds(flooded, paddingPx = 4)
            assertTrue("Expected trimmed width < 100, got ${trimmed.width}", trimmed.width in 41..55)
            assertTrue("Expected trimmed height < 100, got ${trimmed.height}", trimmed.height in 41..55)

            val savedFile = com.example.core.cutout.CutoutEngine.saveCutoutPng(cutoutsDir, "Brahmi Face!", flooded)
            assertTrue(savedFile.exists() && savedFile.length() > 50L)

            val listed = com.example.core.cutout.CutoutEngine.listCutouts(cutoutsDir)
            assertEquals(1, listed.size)
            assertEquals("Brahmi Face", listed.first().name)
            assertTrue(com.example.core.cutout.CutoutEngine.deleteCutout(listed.first()))
            assertTrue(com.example.core.cutout.CutoutEngine.listCutouts(cutoutsDir).isEmpty())

            // 5. MediaFileManager counts cutoutsDir in app storage usage
            val mfm = MediaFileManager(context)
            val beforeBytes = mfm.getAppStorageUsageBytes()
            mfmFile = File(mfm.cutoutsDir, "cutout_usage_test.png").apply { writeBytes(ByteArray(512)) }
            val afterBytes = mfm.getAppStorageUsageBytes()
            assertTrue("Expected cutoutsDir bytes to be counted: before=$beforeBytes after=$afterBytes", afterBytes >= beforeBytes + 512L)
        } finally {
            base.recycle()
            lassoKept?.recycle()
            lassoInv?.recycle()
            erased?.recycle()
            restored?.recycle()
            flooded?.recycle()
            globalKeyed?.recycle()
            trimmed?.recycle()
            mfmFile?.delete()
            cutoutsDir.deleteRecursively()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun batch4_memeFormatsAndFreestyleScrapbookCollage() {
        // 1. MemeFormatEngine: Fake Chat, Breaking News, Tweet/Post Card
        val formatEngine = com.example.core.generator.MemeFormatEngine(context)
        val chatBmp = formatEngine.renderChat(
            config = com.example.core.generator.FakeChatConfig(
                theme = com.example.core.generator.ChatTheme.WHATSAPP_DARK
            ),
            widthPx = 540
        )
        val newsBmp = formatEngine.renderBreakingNews(
            config = com.example.core.generator.BreakingNewsConfig(
                theme = com.example.core.generator.NewsTheme.RED_ALERT
            ),
            widthPx = 540,
            heightPx = 540
        )
        val postBmp = formatEngine.renderSocialPost(
            config = com.example.core.generator.SocialPostConfig(
                theme = com.example.core.generator.PostTheme.LIGHT
            ),
            widthPx = 540
        )
        try {
            assertEquals(540, chatBmp.width)
            assertTrue(chatBmp.height > 400)
            assertEquals(540, newsBmp.width)
            assertEquals(540, newsBmp.height)
            assertEquals(540, postBmp.width)
            assertTrue(postBmp.height > 250)
        } finally {
            chatBmp.recycle()
            newsBmp.recycle()
            postBmp.recycle()
        }

        // 2. Freestyle Scrapbook Collage + CollageFrameStyle round-trip & render
        val freeCol = CollageProjectDocument(
            title = "Scrapbook Test",
            isFreestyle = true,
            frameStyle = com.example.domain.model.CollageFrameStyle.POLAROID,
            cells = listOf(
                CollageCell(freeX = 0.35f, freeY = 0.4f, freeScale = 0.46f, freeRotationDeg = -12f),
                CollageCell(freeX = 0.65f, freeY = 0.6f, freeScale = 0.44f, freeRotationDeg = 10f)
            )
        )
        val decoded = ProjectSerializer.decodeCollageProject(ProjectSerializer.encodeCollageProject(freeCol))
        assertTrue(decoded.isFreestyle)
        assertEquals(com.example.domain.model.CollageFrameStyle.POLAROID, decoded.frameStyle)
        assertEquals(-12f, decoded.cells[0].freeRotationDeg, 0.01f)
        assertEquals(0.44f, decoded.cells[1].freeScale, 0.01f)

        val colEngine = CollageRenderEngine(context)
        val freeBmp = colEngine.renderCollageToBitmap(decoded, 400, 400)
        val comicGrid = colEngine.renderCollageToBitmap(
            decoded.copy(isFreestyle = false, frameStyle = com.example.domain.model.CollageFrameStyle.COMIC),
            400,
            400
        )
        val filmFree = colEngine.renderCollageToBitmap(
            decoded.copy(isFreestyle = true, frameStyle = com.example.domain.model.CollageFrameStyle.FILM),
            400,
            400
        )
        try {
            assertEquals(400, freeBmp.width)
            assertEquals(400, comicGrid.width)
            assertEquals(400, filmFree.width)
        } finally {
            freeBmp.recycle()
            comicGrid.recycle()
            filmFree.recycle()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun batch5_animatedGifAndWebpEncoders() {
        val f1 = android.graphics.Bitmap.createBitmap(128, 128, android.graphics.Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.RED)
        }
        val f2 = android.graphics.Bitmap.createBitmap(128, 128, android.graphics.Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.CYAN)
        }
        val gifFile = File(context.cacheDir, "b5_test_${System.nanoTime()}.gif")
        val webpFile = File(context.cacheDir, "b5_test_${System.nanoTime()}.webp")
        val memeGifFile = File(context.cacheDir, "b5_meme_${System.nanoTime()}.gif")
        val memeWebpFile = File(context.cacheDir, "b5_meme_${System.nanoTime()}.webp")

        try {
            // 1. GIF89a container verification
            com.example.core.export.AnimatedMediaEncoder.encodeGif(listOf(f1, f2), delayMs = 120, outputFile = gifFile)
            val gifBytes = gifFile.readBytes()
            assertTrue("GIF too small: ${gifBytes.size}", gifBytes.size > 800)
            assertEquals("GIF89a", String(gifBytes, 0, 6, Charsets.US_ASCII))
            assertEquals(0x3B.toByte(), gifBytes.last())
            val gifAscii = String(gifBytes, Charsets.ISO_8859_1)
            assertTrue("Expected NETSCAPE2.0 loop extension", gifAscii.contains("NETSCAPE2.0"))

            // 2. Animated WebP RIFF container verification
            com.example.core.export.AnimatedMediaEncoder.encodeAnimatedWebp(
                frames = listOf(f1, f2),
                frameDurationMs = 120,
                outputFile = webpFile,
                targetMaxBytes = com.example.core.export.AnimatedMediaEncoder.WHATSAPP_MAX_BYTES
            )
            val webpBytes = webpFile.readBytes()
            assertTrue("WebP too small: ${webpBytes.size}", webpBytes.size > 40)
            assertTrue("WebP exceeded 500 KB cap: ${webpBytes.size}", webpBytes.size <= com.example.core.export.AnimatedMediaEncoder.WHATSAPP_MAX_BYTES)
            assertEquals("RIFF", String(webpBytes, 0, 4, Charsets.US_ASCII))
            assertEquals("WEBP", String(webpBytes, 8, 4, Charsets.US_ASCII))
            val webpAscii = String(webpBytes, Charsets.ISO_8859_1)
            assertTrue("Missing VP8X chunk", webpAscii.contains("VP8X"))
            assertTrue("Missing ANIM chunk", webpAscii.contains("ANIM"))
            assertTrue("Missing ANMF chunk", webpAscii.contains("ANMF"))

            // 3. Animated Meme Document export (GIF + WhatsApp 512x512 WebP)
            val doc = ImageProjectDocument(
                title = "Bounce Brahmi",
                canvasWidthPx = 512,
                canvasHeightPx = 512,
                layers = listOf(TextLayer(text = "WA STICKER!"))
            )
            val engine = ImageRenderEngine(context)
            com.example.core.export.AnimatedMediaEncoder.exportAnimatedImageMeme(
                renderEngine = engine,
                document = doc,
                outputFile = memeGifFile,
                format = com.example.core.export.AnimatedExportFormat.GIF,
                motion = com.example.core.export.MemeMotionPreset.BOUNCE,
                durationMs = 1800L,
                customFonts = emptyList()
            )
            assertTrue(memeGifFile.exists() && memeGifFile.length() > 1000L)

            com.example.core.export.AnimatedMediaEncoder.exportAnimatedImageMeme(
                renderEngine = engine,
                document = doc,
                outputFile = memeWebpFile,
                format = com.example.core.export.AnimatedExportFormat.ANIMATED_WEBP,
                motion = com.example.core.export.MemeMotionPreset.WIGGLE,
                durationMs = 1800L,
                customFonts = emptyList()
            )
            assertTrue(memeWebpFile.exists() && memeWebpFile.length() in 100L..com.example.core.export.AnimatedMediaEncoder.WHATSAPP_MAX_BYTES.toLong())
        } finally {
            f1.recycle()
            f2.recycle()
            gifFile.delete()
            webpFile.delete()
            memeGifFile.delete()
            memeWebpFile.delete()
        }
    }

    @Test
    fun uxPolish_formatDraftAndTextStylePresets_roundTrip() {
        val draftFile = File(context.cacheDir, "test_format_drafts.json")
        val presetFile = File(context.cacheDir, "test_text_style_presets.json")
        try {
            // 1. FormatDraftStore round-trip + TE/HI/EN starter presets
            assertTrue(com.example.core.generator.FormatDraftStore.chatPresets().map { it.lang }.containsAll(listOf("TE", "HI", "EN")))
            assertTrue(com.example.core.generator.FormatDraftStore.newsPresets().map { it.lang }.containsAll(listOf("TE", "HI", "EN")))
            assertTrue(com.example.core.generator.FormatDraftStore.postPresets().map { it.lang }.containsAll(listOf("TE", "HI", "EN")))

            val bundle = com.example.core.generator.MemeFormatDraftBundle(
                activeFormat = com.example.core.generator.MemeFormatKind.NEWS,
                chatConfig = com.example.core.generator.FakeChatConfig(
                    theme = com.example.core.generator.ChatTheme.INSTAGRAM_DM,
                    contactName = "Manager Bro",
                    messages = listOf(
                        com.example.core.generator.ChatMessageItem(
                            id = "m1",
                            text = "రేపు leave ఉందా?",
                            isOutgoing = true,
                            timeLabel = "9:00 PM",
                            readStatus = com.example.core.generator.ChatReadStatus.DELIVERED
                        )
                    )
                ),
                newsConfig = com.example.core.generator.BreakingNewsConfig(
                    theme = com.example.core.generator.NewsTheme.BLUE_DESK,
                    headline = "Chai Break Extended!",
                    locationTag = "VIZAG"
                ),
                postConfig = com.example.core.generator.SocialPostConfig(
                    theme = com.example.core.generator.PostTheme.DIM,
                    handle = "@test_meme",
                    body = "Monday hits hard"
                )
            )
            com.example.core.generator.FormatDraftStore.saveDraft(draftFile, bundle)
            val loadedDraft = requireNotNull(com.example.core.generator.FormatDraftStore.loadDraft(draftFile))
            assertEquals(com.example.core.generator.MemeFormatKind.NEWS, loadedDraft.activeFormat)
            assertEquals("Manager Bro", loadedDraft.chatConfig.contactName)
            assertEquals(1, loadedDraft.chatConfig.messages.size)
            assertEquals("రేపు leave ఉందా?", loadedDraft.chatConfig.messages.first().text)
            assertEquals("Chai Break Extended!", loadedDraft.newsConfig.headline)
            assertEquals("@test_meme", loadedDraft.postConfig.handle)

            // 2. TextStylePresetStore round-trip + applyTo()
            val sampleLayer = TextLayer(
                text = "MASS PUNCH",
                fontId = "anton",
                fontSizePx = 82f,
                textColorHex = 0xFFFFD43BL,
                depth3dPx = 12f,
                curveDeg = 45f,
                reflectionEnabled = true,
                innerShadowEnabled = true,
                skewX = 0.2f
            )
            val preset = com.example.core.typography.TextStylePreset.fromLayer("My Gold 3D", sampleLayer)
            com.example.core.typography.TextStylePresetStore.saveUserPresets(presetFile, listOf(preset))
            val loadedPresets = com.example.core.typography.TextStylePresetStore.loadUserPresets(presetFile)
            assertEquals(1, loadedPresets.size)
            val applied = loadedPresets.first().applyTo(TextLayer(text = "NEW DIALOGUE"))
            assertEquals("NEW DIALOGUE", applied.text)
            assertEquals(12f, applied.depth3dPx, 0.01f)
            assertEquals(45f, applied.curveDeg, 0.01f)
            assertTrue(applied.reflectionEnabled)
            assertTrue(applied.innerShadowEnabled)
            assertEquals(0.2f, applied.skewX, 0.01f)
            assertTrue(com.example.core.typography.TextStylePresetStore.builtInPresets.size >= 4)
        } finally {
            draftFile.delete()
            presetFile.delete()
        }
    }

    @Test
    fun pixelLabBatch1_shadowOffsets3dAngleAndBubbleFontColor_roundTripAndRender() {
        val doc = ImageProjectDocument(
            title = "PixelLab Batch 1",
            layers = listOf(
                TextLayer(
                    text = "GLOW 3D",
                    shadowEnabled = true,
                    shadowColorHex = 0xFF00D2FFL,
                    shadowRadiusPx = 18f,
                    shadowOffsetX = -6f,
                    shadowOffsetY = 8f,
                    depth3dPx = 10f,
                    depth3dAngleDeg = -35f
                ),
                ShapeLayer(
                    kind = ShapeKind.SPEECH_ROUND,
                    labelText = "సూపర్!",
                    fillColorHex = 0xFFFFFFFFL,
                    strokeColorHex = 0xFF111520L,
                    labelColorHex = 0xFFFF5E7EL,
                    labelFontId = "noto_sans_telugu"
                )
            )
        )
        val encoded = ProjectSerializer.encodeImageProject(doc)
        val decoded = ProjectSerializer.decodeImageProject(encoded)
        val txt = decoded.layers[0] as TextLayer
        val shp = decoded.layers[1] as ShapeLayer
        assertEquals(-6f, txt.shadowOffsetX, 0.01f)
        assertEquals(8f, txt.shadowOffsetY, 0.01f)
        assertEquals(-35f, txt.depth3dAngleDeg, 0.01f)
        assertEquals(0xFF00D2FFL, txt.shadowColorHex)
        assertEquals(0xFFFF5E7EL, shp.labelColorHex)
        assertEquals("noto_sans_telugu", shp.labelFontId)

        val engine = com.example.core.rendering.ImageRenderEngine(context)
        val bmp = engine.renderDocumentToBitmap(decoded, 320, 320)
        assertEquals(320, bmp.width)
        assertEquals(320, bmp.height)
        bmp.recycle()
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun pixelLabBatch2_warmthVignetteGrainScrimAndThumbnails_roundTripAndRender() {
        val baseDoc = ImageProjectDocument(
            title = "Batch 2 Atmosphere",
            backgroundStyle = com.example.domain.model.BackgroundStyle.SOLID,
            backgroundColorHex = 0xFFFFFFFFL,
            baseAdjustments = com.example.domain.model.ImageAdjustments(
                warmth = 0.45f,
                vignette = 0.6f,
                grain = 0.35f,
                scrimMode = com.example.domain.model.GradientScrimMode.BOTTOM,
                scrimIntensity = 0.85f,
                scrimColorHex = 0xFF000000L
            )
        )
        val encoded = ProjectSerializer.encodeImageProject(baseDoc)
        val decoded = ProjectSerializer.decodeImageProject(encoded)
        assertEquals(0.45f, decoded.baseAdjustments.warmth, 0.01f)
        assertEquals(0.6f, decoded.baseAdjustments.vignette, 0.01f)
        assertEquals(0.35f, decoded.baseAdjustments.grain, 0.01f)
        assertEquals(com.example.domain.model.GradientScrimMode.BOTTOM, decoded.baseAdjustments.scrimMode)
        assertEquals(0.85f, decoded.baseAdjustments.scrimIntensity, 0.01f)
        assertEquals(0xFF000000L, decoded.baseAdjustments.scrimColorHex)

        // Verify backward-compatible defaults when loading legacy JSON without new fields
        val legacyDoc = ProjectSerializer.decodeImageProject("""{"projectId":"legacy","title":"Old","layers":[]}""")
        assertEquals(0f, legacyDoc.baseAdjustments.warmth, 0.001f)
        assertEquals(0f, legacyDoc.baseAdjustments.vignette, 0.001f)
        assertEquals(0f, legacyDoc.baseAdjustments.grain, 0.001f)
        assertEquals(com.example.domain.model.GradientScrimMode.NONE, legacyDoc.baseAdjustments.scrimMode)

        val engine = ImageRenderEngine(context)
        val plain = engine.renderDocumentToBitmap(
            baseDoc.copy(baseAdjustments = com.example.domain.model.ImageAdjustments()),
            160,
            160
        )
        val styled = engine.renderDocumentToBitmap(decoded, 160, 160)
        val plainBottomLuma = Color.red(plain.getPixel(80, 152))
        val styledBottomLuma = Color.red(styled.getPixel(80, 152))
        assertTrue("Bottom scrim/vignette should darken bottom edge ($styledBottomLuma vs $plainBottomLuma)", styledBottomLuma < plainBottomLuma)
        plain.recycle()
        styled.recycle()

        val thumbs = engine.renderBaseFilterThumbnails(decoded, thumbSizePx = 64)
        assertEquals(com.example.domain.model.ImageFilterPreset.entries.size, thumbs.size)
        thumbs.values.forEach { bmp ->
            assertEquals(64, bmp.width)
            assertEquals(64, bmp.height)
            bmp.recycle()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun pixelLabBatch3_captionBarFrameAndOverlayMasksShadow_roundTripAndRender() {
        val overlayFile = File(context.cacheDir, "batch3_overlay.png")
        val srcBmp = android.graphics.Bitmap.createBitmap(80, 80, android.graphics.Bitmap.Config.ARGB_8888)
        srcBmp.eraseColor(Color.GREEN)
        overlayFile.outputStream().use { srcBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        srcBmp.recycle()
        try {
            val doc = ImageProjectDocument(
                title = "Batch 3 Frame",
                canvasWidthPx = 200,
                canvasHeightPx = 200,
                backgroundStyle = com.example.domain.model.BackgroundStyle.SOLID,
                backgroundColorHex = 0xFF102040L,
                frameWidthPx = 12f,
                frameColorHex = 0xFFFF0000L,
                headerBarHeightFraction = 0.22f,
                headerBarColorHex = 0xFFFFFFFFL,
                layers = listOf(
                    com.example.domain.model.ImageOverlayLayer(
                        name = "Masked Photo",
                        imageUriOrPath = overlayFile.absolutePath,
                        maskShape = com.example.domain.model.OverlayMaskShape.HEART,
                        shadowEnabled = true,
                        shadowColorHex = 0xAA000000L,
                        shadowRadiusPx = 14f,
                        shadowOffsetY = 8f,
                        borderWidthPx = 4f,
                        borderColorHex = 0xFFFFFFFFL
                    )
                )
            )

            val encoded = ProjectSerializer.encodeImageProject(doc)
            val decoded = ProjectSerializer.decodeImageProject(encoded)
            assertEquals(12f, decoded.frameWidthPx, 0.01f)
            assertEquals(0xFFFF0000L, decoded.frameColorHex)
            assertEquals(0.22f, decoded.headerBarHeightFraction, 0.01f)
            assertEquals(0xFFFFFFFFL, decoded.headerBarColorHex)
            val decodedOverlay = decoded.layers.first() as com.example.domain.model.ImageOverlayLayer
            assertEquals(com.example.domain.model.OverlayMaskShape.HEART, decodedOverlay.maskShape)
            assertTrue(decodedOverlay.shadowEnabled)
            assertEquals(14f, decodedOverlay.shadowRadiusPx, 0.01f)
            assertEquals(8f, decodedOverlay.shadowOffsetY, 0.01f)

            val legacy = ProjectSerializer.decodeImageProject(
                """{"projectId":"old","title":"Old","layers":[{"layerType":"IMAGE","id":"i1","imageUriOrPath":"x.png"}]}"""
            )
            assertEquals(0f, legacy.frameWidthPx, 0.001f)
            assertEquals(0f, legacy.headerBarHeightFraction, 0.001f)
            val legacyOverlay = legacy.layers.first() as com.example.domain.model.ImageOverlayLayer
            assertEquals(com.example.domain.model.OverlayMaskShape.ROUNDED_RECT, legacyOverlay.maskShape)
            assertEquals(false, legacyOverlay.shadowEnabled)

            val engine = ImageRenderEngine(context)
            val rendered = engine.renderDocumentToBitmap(decoded, 200, 200)
            // Extreme corner should be red outer frame
            val corner = rendered.getPixel(2, 2)
            assertTrue("Outer corner should be red frame (got $corner)", Color.red(corner) > 220 && Color.blue(corner) < 30)
            // Top bar interior should be white
            val barPx = rendered.getPixel(100, 24)
            assertTrue("Top header bar should be white (got $barPx)", Color.red(barPx) > 235 && Color.green(barPx) > 235 && Color.blue(barPx) > 235)
            rendered.recycle()

            // Smoke-test all mask shapes with shadow enabled
            com.example.domain.model.OverlayMaskShape.entries.forEach { shape ->
                val shapeDoc = decoded.copy(
                    layers = listOf(decodedOverlay.copy(maskShape = shape))
                )
                val b = engine.renderDocumentToBitmap(shapeDoc, 160, 160)
                assertEquals(160, b.width)
                b.recycle()
            }
        } finally {
            overlayFile.delete()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun inlineWordHighlight_roundTripsAndRendersDualColors() {
        val doc = ImageProjectDocument(
            title = "Two-Tone Caption",
            canvasWidthPx = 400,
            canvasHeightPx = 220,
            backgroundStyle = com.example.domain.model.BackgroundStyle.SOLID,
            backgroundColorHex = 0xFF0A0D16L,
            layers = listOf(
                TextLayer(
                    text = "WHITE *YELLOW*",
                    x = 0.5f,
                    y = 0.5f,
                    fontId = "plus_jakarta_sans",
                    fontSizePx = 56f,
                    textColorHex = 0xFFFFFFFFL,
                    highlightColorHex = 0xFFFFE02AL,
                    strokeWidthPx = 0f,
                    shadowEnabled = false
                )
            )
        )
        val encoded = ProjectSerializer.encodeImageProject(doc)
        val decoded = ProjectSerializer.decodeImageProject(encoded)
        val decodedText = decoded.layers.first() as TextLayer
        assertEquals(0xFFFFE02AL, decodedText.highlightColorHex)

        // Verify legacy JSON without highlightColorHex defaults cleanly to yellow
        val legacy = ProjectSerializer.decodeImageProject(
            """{"projectId":"p1","title":"Old","layers":[{"layerType":"TEXT","id":"t1","text":"A *B*"}]}"""
        )
        assertEquals(0xFFFFE02AL, (legacy.layers.first() as TextLayer).highlightColorHex)

        val engine = ImageRenderEngine(context)
        val bmp = engine.renderDocumentToBitmap(decoded, 400, 220)
        var whiteCount = 0
        var yellowCount = 0
        for (y in 40 until 180) {
            for (x in 10 until 390) {
                val p = bmp.getPixel(x, y)
                val r = Color.red(p)
                val g = Color.green(p)
                val b = Color.blue(p)
                if (r > 230 && g > 230 && b > 230) whiteCount++
                if (r > 230 && g > 195 && b < 80) yellowCount++
            }
        }
        bmp.recycle()
        assertTrue("Expected white glyph pixels, got $whiteCount", whiteCount > 100)
        assertTrue("Expected yellow highlighted glyph pixels, got $yellowCount", yellowCount > 100)
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun bubblePresetCatalog_all15RoundTripAndRenderCleanly() {
        val bubbles = com.example.data.local.BubblePresetCatalog.comicBubbles
        val callouts = com.example.data.local.BubblePresetCatalog.quickCallouts
        assertEquals(7, bubbles.size)
        assertEquals(8, callouts.size)

        val allIds = com.example.data.local.BubblePresetCatalog.allPresets.map { it.id }
        assertEquals("Bubble preset IDs must be unique", allIds.size, allIds.toSet().size)

        val fontIds = FontCatalog.bundledFonts.map { it.id }.toSet()
        val engine = ImageRenderEngine(context)
        com.example.data.local.BubblePresetCatalog.allPresets.forEach { preset ->
            assertTrue("Preset ${preset.id} uses unknown font ${preset.labelFontId}", preset.labelFontId in fontIds)
            assertTrue("Preset ${preset.id} should have non-blank sample text", preset.labelText.isNotBlank())

            val layer = preset.toShapeLayer(x = 0.5f, y = 0.5f)
            val doc = ImageProjectDocument(
                title = "Preset ${preset.id}",
                canvasWidthPx = 320,
                canvasHeightPx = 220,
                backgroundStyle = com.example.domain.model.BackgroundStyle.SOLID,
                backgroundColorHex = 0xFF0A0D16L,
                layers = listOf(layer)
            )
            val decoded = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(doc))
            val decodedShape = decoded.layers.single() as com.example.domain.model.ShapeLayer
            assertEquals(preset.kind, decodedShape.kind)
            assertEquals(preset.fillColorHex, decodedShape.fillColorHex)
            assertEquals(preset.strokeColorHex, decodedShape.strokeColorHex)
            assertEquals(preset.labelText, decodedShape.labelText)
            assertEquals(preset.tailDir, decodedShape.tailDir)

            val bmp = engine.renderDocumentToBitmap(decoded, 320, 220)
            var changedPixels = 0
            for (y in 20 until 200 step 4) {
                for (x in 20 until 300 step 4) {
                    if (bmp.getPixel(x, y) != Color.rgb(10, 13, 22)) changedPixels++
                }
            }
            bmp.recycle()
            assertTrue("Expected preset ${preset.id} to draw visible pixels, got $changedPixels", changedPixels > 50)
        }

        // Verify quick reaction stamps category exists and is populated
        val reactions = com.example.data.local.StickerCatalogData.allStickers.filter {
            it.category == com.example.domain.model.StickerCategory.REACTIONS
        }
        assertTrue("Expected reaction stamps to be populated", reactions.size >= 7)
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun brushStyles_neonGlowAndFocusBoxRoundTripAndRender() {
        val doc = ImageProjectDocument(
            title = "Neon & Box Brush Test",
            canvasWidthPx = 300,
            canvasHeightPx = 300,
            backgroundStyle = com.example.domain.model.BackgroundStyle.SOLID,
            backgroundColorHex = 0xFF0A0D16L,
            layers = listOf(
                DrawingLayer(
                    strokes = listOf(
                        DrawingStroke(
                            style = BrushStyle.NEON_GLOW,
                            colorHex = 0xFF00D2FFL,
                            widthFraction = 0.04f,
                            points = listOf(StrokePoint(0.2f, 0.25f), StrokePoint(0.8f, 0.25f))
                        ),
                        DrawingStroke(
                            style = BrushStyle.RECTANGLE,
                            colorHex = 0xFFFFD43BL,
                            widthFraction = 0.03f,
                            points = listOf(StrokePoint(0.25f, 0.55f), StrokePoint(0.75f, 0.85f))
                        )
                    )
                )
            )
        )
        val decoded = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(doc))
        val strokes = (decoded.layers.single() as DrawingLayer).strokes
        assertEquals(listOf(BrushStyle.NEON_GLOW, BrushStyle.RECTANGLE), strokes.map { it.style })

        val bmp = ImageRenderEngine(context).renderDocumentToBitmap(decoded, 300, 300)
        try {
            // Neon core at (150, 75) should be bright near-white
            val neonCore = bmp.getPixel(150, 75)
            assertTrue("Expected bright white-hot neon core, got #${Integer.toHexString(neonCore)}", Color.red(neonCore) > 200 && Color.blue(neonCore) > 220)
            // Neon halo slightly off center at (150, 88) should be cyan-tinted over dark background
            val neonHalo = bmp.getPixel(150, 88)
            assertTrue("Expected cyan glow halo, got #${Integer.toHexString(neonHalo)}", Color.blue(neonHalo) > Color.red(neonHalo) + 25)
            // Focus box edge at top edge (150, 165) should be yellow; box interior (150, 210) stays dark background
            val boxEdge = bmp.getPixel(150, 165)
            val boxInside = bmp.getPixel(150, 210)
            assertTrue("Expected yellow box stroke, got #${Integer.toHexString(boxEdge)}", Color.red(boxEdge) > 200 && Color.green(boxEdge) > 160 && Color.blue(boxEdge) < 100)
            assertTrue("Expected hollow box interior, got #${Integer.toHexString(boxInside)}", Color.red(boxInside) < 35)
        } finally {
            bmp.recycle()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun quoteCardFormat_allThemesRenderAndDraftRoundTrips() {
        val engine = com.example.core.generator.MemeFormatEngine(context)
        val presets = com.example.core.generator.FormatDraftStore.quotePresets()
        assertEquals(3, presets.size)

        // All 4 themes must render crisp non-empty images with distinct corner colors
        val cornerColors = com.example.core.generator.QuoteTheme.entries.map { theme ->
            val bmp = engine.renderQuoteCard(
                com.example.core.generator.QuoteCardConfig(
                    theme = theme,
                    badgeText = "PUBLIC NOTICE",
                    quoteText = "Coffee first.\nMeetings second.",
                    authorText = "Desk Philosopher",
                    footerTag = "@daily_notes"
                ),
                widthPx = 480,
                heightPx = 480
            )
            assertEquals(480, bmp.width)
            assertEquals(480, bmp.height)
            val corner = bmp.getPixel(4, 4)
            bmp.recycle()
            corner
        }
        assertEquals("Each QuoteTheme should render a distinct background", 4, cornerColors.toSet().size)

        // Draft store round-trips activeFormat=QUOTE and full QuoteCardConfig
        val draftFile = File(context.cacheDir, "quote_draft_test.json")
        try {
            val expected = com.example.core.generator.QuoteCardConfig(
                theme = com.example.core.generator.QuoteTheme.CYBER_NEON,
                badgeText = "REALITY CHECK",
                quoteText = "Tomorrow is always busy.",
                authorText = "Everyone",
                footerTag = "@demo_page",
                showQuoteMark = false
            )
            com.example.core.generator.FormatDraftStore.saveDraft(
                draftFile,
                com.example.core.generator.MemeFormatDraftBundle(
                    activeFormat = com.example.core.generator.MemeFormatKind.QUOTE,
                    quoteConfig = expected
                )
            )
            val loaded = com.example.core.generator.FormatDraftStore.loadDraft(draftFile)
            assertNotNull(loaded)
            assertEquals(com.example.core.generator.MemeFormatKind.QUOTE, loaded!!.activeFormat)
            assertEquals(expected, loaded.quoteConfig)

            // Legacy JSON without "quote" field decodes safely
            draftFile.writeText("""{"activeFormat":"NEWS"}""")
            val legacy = com.example.core.generator.FormatDraftStore.loadDraft(draftFile)
            assertNotNull(legacy)
            assertEquals(com.example.core.generator.MemeFormatKind.NEWS, legacy!!.activeFormat)
            assertEquals(com.example.core.generator.QuoteTheme.DARK_GOLD, legacy.quoteConfig.theme)
        } finally {
            draftFile.delete()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun cutoutEngine_autoEdgeRemovalAndStickerOutline() {
        // Build a 100x100 white background with a dark subject square (25..75) containing an interior white shirt spot (42..58)
        val src = android.graphics.Bitmap.createBitmap(100, 100, android.graphics.Bitmap.Config.ARGB_8888)
        src.eraseColor(Color.WHITE)
        val c = android.graphics.Canvas(src)
        c.drawRect(25f, 25f, 75f, 75f, android.graphics.Paint().apply { color = Color.rgb(30, 40, 60) })
        c.drawRect(42f, 42f, 58f, 58f, android.graphics.Paint().apply { color = Color.WHITE })

        val removed = com.example.core.cutout.CutoutEngine.removeEdgeBackground(src, tolerance = 0.15f)
        try {
            // Outer corners must be erased (alpha = 0)
            assertEquals(0, Color.alpha(removed.getPixel(5, 5)))
            assertEquals(0, Color.alpha(removed.getPixel(94, 94)))
            // Dark subject body stays opaque
            assertEquals(255, Color.alpha(removed.getPixel(30, 30)))
            // Interior white spot stays opaque (protected because flood only starts from outer corners!)
            assertEquals(255, Color.alpha(removed.getPixel(50, 50)))

            val trimmed = com.example.core.cutout.CutoutEngine.trimTransparentBounds(removed, paddingPx = 2)
            val outlined = com.example.core.cutout.CutoutEngine.applyStickerOutline(trimmed, outlineWidthPx = 8f, outlineColor = Color.YELLOW)
            try {
                assertTrue("Outline must expand bitmap width", outlined.width > trimmed.width + 12)
                assertTrue("Outline must expand bitmap height", outlined.height > trimmed.height + 12)
                // Just outside the subject's left edge should now be solid yellow sticker outline
                val edgePx = outlined.getPixel(6, outlined.height / 2)
                assertTrue(
                    "Expected yellow sticker border pixel, got #${Integer.toHexString(edgePx)}",
                    Color.alpha(edgePx) > 200 && Color.red(edgePx) > 220 && Color.green(edgePx) > 200 && Color.blue(edgePx) < 40
                )
            } finally {
                trimmed.recycle()
                outlined.recycle()
            }
        } finally {
            src.recycle()
            removed.recycle()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun collage_gradientBackgroundSwapAndFilterAllRenderCleanly() {
        val docA = CollageProjectDocument(
            title = "Gradient Test A",
            canvasWidthPx = 256,
            canvasHeightPx = 256,
            layoutId = "c2_h",
            backgroundStyle = com.example.domain.model.BackgroundStyle.GRADIENT_LINEAR,
            backgroundColorHex = 0xFFFF0000L,
            backgroundEndColorHex = 0xFF0000FFL,
            borderWidthPx = 32f,
            spacingPx = 24f,
            cells = listOf(
                CollageCell(filterPreset = com.example.domain.model.ImageFilterPreset.VIVID),
                CollageCell(filterPreset = com.example.domain.model.ImageFilterPreset.VIVID)
            )
        )
        val docSwapped = docA.copy(
            backgroundColorHex = docA.backgroundEndColorHex,
            backgroundEndColorHex = docA.backgroundColorHex
        )
        val engine = CollageRenderEngine(context)
        val bmpA = engine.renderCollageToBitmap(docA, 256, 256)
        val bmpSwapped = engine.renderCollageToBitmap(docSwapped, 256, 256)
        try {
            val topA = bmpA.getPixel(4, 4)
            val topSwapped = bmpSwapped.getPixel(4, 4)
            assertTrue("Expected red-dominant top-left before swap, got #${Integer.toHexString(topA)}", Color.red(topA) > Color.blue(topA) + 80)
            assertTrue("Expected blue-dominant top-left after swap, got #${Integer.toHexString(topSwapped)}", Color.blue(topSwapped) > Color.red(topSwapped) + 80)

            val decoded = ProjectSerializer.decodeCollageProject(ProjectSerializer.encodeCollageProject(docSwapped))
            assertEquals(com.example.domain.model.BackgroundStyle.GRADIENT_LINEAR, decoded.backgroundStyle)
            assertEquals(0xFF0000FFL, decoded.backgroundColorHex)
            assertEquals(0xFFFF0000L, decoded.backgroundEndColorHex)
            assertTrue(decoded.cells.all { it.filterPreset == com.example.domain.model.ImageFilterPreset.VIVID })
        } finally {
            bmpA.recycle()
            bmpSwapped.recycle()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun cropPreview_rendersFullUncroppedPhotoAndRespectsRotation() {
        val srcFile = java.io.File(context.cacheDir, "crop_test_src.png")
        val srcBmp = android.graphics.Bitmap.createBitmap(200, 100, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(srcBmp)
        c.drawColor(Color.RED)
        val bluePaint = android.graphics.Paint().apply { color = Color.BLUE }
        c.drawRect(100f, 0f, 200f, 100f, bluePaint)
        java.io.FileOutputStream(srcFile).use { srcBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        srcBmp.recycle()

        try {
            val doc = ImageProjectDocument(
                canvasWidthPx = 400,
                canvasHeightPx = 400,
                baseImagePath = srcFile.absolutePath,
                baseAdjustments = com.example.domain.model.ImageAdjustments(
                    cropLeft = 0.0f,
                    cropTop = 0.0f,
                    cropRight = 0.45f, // tight crop to left RED half only
                    cropBottom = 1.0f,
                    rotationQuarterTurns = 0
                )
            )
            val engine = ImageRenderEngine(context)
            val uncropped = engine.renderUncroppedBaseForCrop(doc, maxDimensionPx = 400)
            assertNotNull(uncropped)
            uncropped!!
            try {
                // Full 2:1 uncropped aspect preserved, NOT cropped to 0.45 width
                assertTrue("Expected landscape 2:1 uncropped preview", uncropped.width > uncropped.height * 1.8f)
                assertTrue("Left side should stay RED", Color.red(uncropped.getPixel(10, 50)) > 200)
                assertTrue("Right side should still show BLUE uncropped", Color.blue(uncropped.getPixel(uncropped.width - 10, 50)) > 200)
            } finally {
                uncropped.recycle()
            }

            // 90° clockwise rotation swaps dimensions to portrait 1:2
            val rotatedDoc = doc.copy(
                baseAdjustments = doc.baseAdjustments.copy(rotationQuarterTurns = 1)
            )
            val rotBmp = engine.renderUncroppedBaseForCrop(rotatedDoc, maxDimensionPx = 400)
            assertNotNull(rotBmp)
            rotBmp!!
            try {
                assertTrue("Expected portrait 1:2 after 90° rotation", rotBmp.height > rotBmp.width * 1.8f)
            } finally {
                rotBmp.recycle()
            }
        } finally {
            srcFile.delete()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun imageOverlayLayer_cropRoundTripsInSerializerAndRendersUncropped() {
        val overlayFile = java.io.File(context.cacheDir, "overlay_crop_src.png")
        val srcBmp = android.graphics.Bitmap.createBitmap(160, 80, android.graphics.Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(srcBmp)
        canvas.drawColor(Color.GREEN)
        canvas.drawRect(80f, 0f, 160f, 80f, android.graphics.Paint().apply { color = Color.YELLOW })
        java.io.FileOutputStream(overlayFile).use { srcBmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        srcBmp.recycle()

        try {
            val layer = com.example.domain.model.ImageOverlayLayer(
                imageUriOrPath = overlayFile.absolutePath,
                cropLeft = 0.05f,
                cropTop = 0.1f,
                cropRight = 0.45f,
                cropBottom = 0.9f
            )
            val doc = ImageProjectDocument(title = "Overlay Crop", layers = listOf(layer))
            val decoded = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(doc))
            val decodedLayer = decoded.layers.filterIsInstance<com.example.domain.model.ImageOverlayLayer>().single()
            assertEquals(0.05f, decodedLayer.cropLeft, 0.001f)
            assertEquals(0.1f, decodedLayer.cropTop, 0.001f)
            assertEquals(0.45f, decodedLayer.cropRight, 0.001f)
            assertEquals(0.9f, decodedLayer.cropBottom, 0.001f)

            val engine = ImageRenderEngine(context)
            val uncropped = engine.renderUncroppedOverlayForCrop(decodedLayer, maxDimensionPx = 300)
            assertNotNull(uncropped)
            uncropped!!
            try {
                assertTrue("Expected full 2:1 overlay width", uncropped.width > uncropped.height * 1.8f)
                assertTrue("Right half must still be yellow", Color.green(uncropped.getPixel(uncropped.width - 10, 40)) > 200 && Color.red(uncropped.getPixel(uncropped.width - 10, 40)) > 200)
            } finally {
                uncropped.recycle()
            }
        } finally {
            overlayFile.delete()
        }
    }

    @Test
    @org.robolectric.annotation.GraphicsMode(org.robolectric.annotation.GraphicsMode.Mode.NATIVE)
    fun viralFormats_pollAndSplitRenderAndPersistDrafts() {
        val engine = com.example.core.generator.MemeFormatEngine(context)
        val pollCfg = com.example.core.generator.PollCardConfig(
            theme = com.example.core.generator.PollTheme.SUNSET,
            questionText = "Chai or Coffee?",
            optionAText = "Masala Chai",
            optionBText = "Filter Coffee",
            optionAPercent = 71,
            totalVotesLabel = "9.8K votes",
            footerTag = "@tea_gang"
        )
        val splitCfg = com.example.core.generator.SplitCardConfig(
            orientation = com.example.core.generator.SplitOrientation.TOP_BOTTOM,
            headerText = "DAY 1 vs DAY 30",
            leftLabel = "START",
            rightLabel = "FINISH",
            footerTag = "@split_test"
        )
        val pollBmp = engine.renderPollCard(pollCfg, widthPx = 640, heightPx = 640)
        val splitBmp = engine.renderSplitCard(splitCfg, widthPx = 640, heightPx = 640)
        try {
            assertEquals(640, pollBmp.width)
            assertEquals(640, pollBmp.height)
            assertEquals(640, splitBmp.width)
            assertEquals(640, splitBmp.height)
        } finally {
            pollBmp.recycle()
            splitBmp.recycle()
        }

        val draftFile = java.io.File(context.cacheDir, "poll_split_draft.json")
        try {
            val bundle = com.example.core.generator.MemeFormatDraftBundle(
                activeFormat = com.example.core.generator.MemeFormatKind.POLL,
                pollConfig = pollCfg,
                splitConfig = splitCfg
            )
            com.example.core.generator.FormatDraftStore.saveDraft(draftFile, bundle)
            val loaded = com.example.core.generator.FormatDraftStore.loadDraft(draftFile)
            assertNotNull(loaded)
            loaded!!
            assertEquals(com.example.core.generator.MemeFormatKind.POLL, loaded.activeFormat)
            assertEquals(71, loaded.pollConfig.optionAPercent)
            assertEquals("Masala Chai", loaded.pollConfig.optionAText)
            assertEquals(com.example.core.generator.SplitOrientation.TOP_BOTTOM, loaded.splitConfig.orientation)
            assertEquals("DAY 1 vs DAY 30", loaded.splitConfig.headerText)

            // Legacy JSON without poll/split keys must load safely with defaults
            draftFile.writeText("""{"activeFormat":"CHAT"}""")
            val legacy = com.example.core.generator.FormatDraftStore.loadDraft(draftFile)
            assertNotNull(legacy)
            assertEquals(com.example.core.generator.MemeFormatKind.CHAT, legacy!!.activeFormat)
            assertEquals(64, legacy.pollConfig.optionAPercent)
            assertEquals(com.example.core.generator.SplitOrientation.SIDE_BY_SIDE, legacy.splitConfig.orientation)
        } finally {
            draftFile.delete()
        }
    }
}

