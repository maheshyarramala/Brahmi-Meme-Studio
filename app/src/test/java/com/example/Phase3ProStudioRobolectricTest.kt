package com.example

import android.graphics.Bitmap
import android.graphics.Color
import com.example.core.rendering.CloneStampEngine
import com.example.core.rendering.CurvePoint
import com.example.core.rendering.RgbCurvesEngine
import com.example.core.storage.CustomStickerStore
import com.example.core.video.ExportEngine
import com.example.data.local.ProjectSerializer
import com.example.domain.model.AudioClip
import com.example.domain.model.DrawingLayer
import com.example.domain.model.ImageAdjustments
import com.example.domain.model.ImageOverlayLayer
import com.example.domain.model.ImageProjectDocument
import com.example.domain.model.ShapeLayer
import com.example.domain.model.StickerLayer
import com.example.domain.model.TextLayer
import com.example.domain.model.TrackType
import com.example.domain.model.VideoClip
import com.example.domain.model.VideoProjectDocument
import com.example.domain.model.VideoTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import kotlin.io.path.createTempDirectory
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class Phase3ProStudioRobolectricTest {

    @Test
    fun videoExport_speedMathAndPitchPreservingParametersAreAccurate() {
        assertFalse(ExportEngine.isSpeedModified(1.0f))
        assertFalse(ExportEngine.isSpeedModified(1.01f))
        assertTrue(ExportEngine.isSpeedModified(0.5f))
        assertTrue(ExportEngine.isSpeedModified(2.0f))
        assertTrue(ExportEngine.isSpeedModified(0.25f))
        assertTrue(ExportEngine.isSpeedModified(4.0f))

        // 4s clip at 2.0x = 2.0s (2,000,000 us); at 0.5x = 8.0s (8,000,000 us)
        assertEquals(2_000_000L, ExportEngine.computeSpeedAdjustedDurationUs(1000L, 5000L, 2.0f))
        assertEquals(8_000_000L, ExportEngine.computeSpeedAdjustedDurationUs(1000L, 5000L, 0.5f))
        assertEquals(4_000_000L, ExportEngine.computeSpeedAdjustedDurationUs(0L, 4000L, 1.0f))
        // Clamps out-of-range speeds safely
        assertEquals(1_000_000L, ExportEngine.computeSpeedAdjustedDurationUs(0L, 4000L, 99.0f))
        assertEquals(16_000_000L, ExportEngine.computeSpeedAdjustedDurationUs(0L, 4000L, 0.01f))

        val params = ExportEngine.createConstantSpeedParameters(1.5f)
        assertTrue(params.shouldMaintainPitch)
        assertEquals(1.5f, params.speedProvider.getSpeed(0L), 0.001f)
        assertEquals(1.5f, params.speedProvider.getSpeed(5_000_000L), 0.001f)
    }

    @Test
    fun rgbCurves_identityIsNoOpAndChannelCurvesShiftPixelsAndPersist() {
        assertFalse(RgbCurvesEngine.hasAnyActiveCurve("", "", "", ""))
        assertTrue(RgbCurvesEngine.isIdentity(RgbCurvesEngine.DEFAULT_POINTS))

        val bmp = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.argb(255, 100, 100, 100))
        }
        // Identity returns exact same instance (zero copy allocation)
        val same = RgbCurvesEngine.applyCurves(bmp, "", "", "", "")
        assertTrue(same === bmp)

        // Lift red midtones strongly while leaving green/blue linear
        val redBoost = RgbCurvesEngine.encodePoints(
            listOf(CurvePoint(0f, 0f), CurvePoint(0.4f, 0.78f), CurvePoint(1f, 1f))
        )
        val masterContrast = RgbCurvesEngine.encodePoints(
            listOf(CurvePoint(0f, 0f), CurvePoint(0.25f, 0.15f), CurvePoint(0.75f, 0.85f), CurvePoint(1f, 1f))
        )
        val curved = RgbCurvesEngine.applyCurves(bmp, masterContrast, redBoost, "", "")
        val px = curved.getPixel(8, 8)
        assertTrue("Red channel should be boosted above 160, got ${Color.red(px)}", Color.red(px) > 160)
        assertTrue("Green channel should stay well below boosted red", Color.green(px) < Color.red(px) - 50)
        assertEquals(255, Color.alpha(px))

        // Verify JSON round-trip persistence
        val doc = ImageProjectDocument(
            title = "Curve Test",
            baseAdjustments = ImageAdjustments(
                curvesMaster = masterContrast,
                curvesRed = redBoost,
                curvesGreen = "",
                curvesBlue = RgbCurvesEngine.encodePoints(listOf(CurvePoint(0f, 0.08f), CurvePoint(1f, 0.92f)))
            )
        )
        val restored = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(doc))
        assertEquals(masterContrast, restored.baseAdjustments.curvesMaster)
        assertEquals(redBoost, restored.baseAdjustments.curvesRed)
        assertEquals("", restored.baseAdjustments.curvesGreen)
        assertTrue(restored.baseAdjustments.curvesBlue.isNotBlank())

        bmp.recycle()
    }

    @Test
    fun cloneStamp_copiesSourcePixelsWithFeatheredEdgesWithoutMutatingBase() {
        val base = Bitmap.createBitmap(80, 80, Bitmap.Config.ARGB_8888)
        base.eraseColor(Color.argb(255, 20, 40, 220)) // Blue canvas
        // Bright red patch on left side (source region)
        for (y in 10..30) {
            for (x in 10..30) {
                base.setPixel(x, y, Color.argb(255, 240, 30, 30))
            }
        }

        val cloned = CloneStampEngine.applyCloneStroke(
            base = base,
            strokePointsNorm = listOf(0.75f to 0.75f, 0.78f to 0.75f),
            params = CloneStampEngine.CloneParams(
                sourceXNorm = 0.25f, // red square at (20, 20)
                sourceYNorm = 0.25f,
                radiusFraction = 0.12f,
                hardness = 0.4f,
                opacity = 1.0f
            )
        )

        // Base bitmap must remain untouched blue at destination center
        assertTrue(Color.blue(base.getPixel(60, 60)) > 180)
        // Cloned bitmap must now contain red pixels sampled from source
        val center = cloned.getPixel(60, 60)
        assertTrue("Center of clone dab should be red, got r=${Color.red(center)} b=${Color.blue(center)}", Color.red(center) > 200)
        assertTrue(Color.blue(center) < 80)

        // Feathered edge should blend between red and blue (neither pure source nor pure base)
        val edge = cloned.getPixel(68, 60)
        assertTrue("Edge pixel should be feather-blended, got r=${Color.red(edge)} b=${Color.blue(edge)}",
            Color.red(edge) in 25..235 && Color.blue(edge) in 25..215)

        // Far untouched corner stays pure blue
        assertEquals(Color.argb(255, 20, 40, 220), cloned.getPixel(2, 78))

        base.recycle()
        cloned.recycle()
    }

    @Test
    fun layerGrouping_persistsGroupIdAcrossAllLayerTypesAndClearsOnDuplicate() {
        val gId = "grp_demo_01"
        val txt = TextLayer(text = "Title", groupId = gId)
        val stk = StickerLayer(stickerId = "brahmi_wow", groupId = gId)
        val shp = ShapeLayer(groupId = gId)
        val img = ImageOverlayLayer(imageUriOrPath = "/tmp/fake.png", groupId = gId)
        val drw = DrawingLayer(groupId = gId)

        assertEquals(gId, txt.groupId)
        assertNull(txt.withGroup(null).groupId)
        assertNull(txt.duplicateWithNewId().groupId)
        assertNull(stk.duplicateWithNewId().groupId)
        assertNull(shp.duplicateWithNewId().groupId)
        assertNull(img.duplicateWithNewId().groupId)
        assertNull(drw.duplicateWithNewId().groupId)

        val doc = ImageProjectDocument(layers = listOf(txt, stk, shp, img, drw))
        val restored = ProjectSerializer.decodeImageProject(ProjectSerializer.encodeImageProject(doc))
        assertEquals(5, restored.layers.size)
        restored.layers.forEach { l ->
            assertEquals("Layer ${l.name} must preserve groupId", gId, l.groupId)
        }
    }

    @Test
    fun customStickerStore_importsTransparentPngOrganizesFavoritesSearchesAndDeletes() {
        val tempRoot = createTempDirectory("sticker_store_test").toFile()
        try {
            val srcPng = File(tempRoot, "transparent_source.png")
            val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
            bmp.eraseColor(Color.TRANSPARENT)
            for (y in 16..48) {
                for (x in 16..48) {
                    bmp.setPixel(x, y, Color.argb(255, 255, 200, 0))
                }
            }
            FileOutputStream(srcPng).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bmp.recycle()

            val imported = CustomStickerStore.importFromFile(
                filesDir = tempRoot,
                sourceFile = srcPng,
                name = "Brahmi Shock",
                collection = "Reactions"
            )
            assertTrue(imported != null)
            val asset = imported!!
            assertTrue(File(asset.filePath).exists())
            assertEquals("Reactions", asset.collection)
            assertTrue(CustomStickerStore.totalStorageBytes(tempRoot) > 0L)

            // Verify transparency was preserved after import
            val decoded = android.graphics.BitmapFactory.decodeFile(asset.filePath)
            assertEquals("Corner pixel must stay transparent", 0, Color.alpha(decoded.getPixel(2, 2)))
            assertEquals("Center pixel must stay opaque", 255, Color.alpha(decoded.getPixel(32, 32)))
            decoded.recycle()

            // Favorite, filter, search, rename, move collection
            CustomStickerStore.toggleFavorite(tempRoot, asset.id)
            var all = CustomStickerStore.loadAll(tempRoot)
            assertTrue(all.first().isFavorite)
            assertEquals(1, CustomStickerStore.filter(all, "shock", "Favorites").size)
            assertEquals(0, CustomStickerStore.filter(all, "nope", "All").size)

            all = CustomStickerStore.rename(tempRoot, asset.id, "Shocked Face")
            assertEquals("Shocked Face", all.first().name)
            all = CustomStickerStore.moveToCollection(tempRoot, asset.id, "Telugu Memes")
            assertEquals("Telugu Memes", all.first().collection)
            assertTrue(CustomStickerStore.collections(all).contains("Telugu Memes"))

            // Delete cleans up both index and disk file
            all = CustomStickerStore.delete(tempRoot, asset.id)
            assertTrue(all.isEmpty())
            assertFalse(File(asset.filePath).exists())
            assertEquals(0L, CustomStickerStore.totalStorageBytes(tempRoot))
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    @Test
    fun videoProject_persistsMixedSpeedClipsAndVoiceOverAudioFlags() {
        val project = VideoProjectDocument(
            title = "Speed & VO Audit",
            tracks = listOf(
                VideoTrack(
                    type = TrackType.MAIN_VIDEO,
                    videoClips = listOf(
                        VideoClip(mediaPath = "/tmp/a.mp4", displayName = "Clip A", sourceDurationMs = 4000L, trimStartMs = 0L, trimEndMs = 4000L, speed = 0.5f),
                        VideoClip(mediaPath = "/tmp/b.mp4", displayName = "Clip B", sourceDurationMs = 4000L, trimStartMs = 0L, trimEndMs = 4000L, speed = 2.0f, timelineStartMs = 8000L)
                    )
                ),
                VideoTrack(
                    type = TrackType.AUDIO,
                    audioClips = listOf(
                        AudioClip(mediaPath = "/tmp/vo.m4a", displayName = "Commentary", sourceDurationMs = 3000L, trimEndMs = 3000L, isVoiceOver = true)
                    )
                )
            )
        )
        val restored = ProjectSerializer.decodeVideoProject(ProjectSerializer.encodeVideoProject(project))
        val mainClips = restored.tracks.first { it.type == TrackType.MAIN_VIDEO }.videoClips
        assertEquals(2, mainClips.size)
        assertTrue(abs(mainClips[0].speed - 0.5f) < 0.01f)
        assertEquals(8000L, mainClips[0].effectiveDurationMs)
        assertTrue(abs(mainClips[1].speed - 2.0f) < 0.01f)
        assertEquals(2000L, mainClips[1].effectiveDurationMs)

        val voClips = restored.tracks.first { it.type == TrackType.AUDIO }.audioClips
        assertEquals(1, voClips.size)
        assertTrue(voClips.first().isVoiceOver)
        assertNotEquals("", voClips.first().displayName)
    }
}
