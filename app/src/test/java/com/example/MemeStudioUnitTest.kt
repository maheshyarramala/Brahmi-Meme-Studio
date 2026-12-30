package com.example

import com.example.core.audio.BuiltInSfxCatalog
import com.example.core.common.CanvasPresets
import com.example.core.common.UndoRedoStack
import com.example.core.storage.ProjectBackupManager
import com.example.core.typography.FontCatalog
import com.example.core.video.AudioMixer
import com.example.core.video.AudioMixingMath
import com.example.core.video.ClipManager
import com.example.core.video.KeyframeEngine
import com.example.core.video.TimelineEngine
import com.example.core.video.TransitionEngine
import com.example.data.local.DialoguePresetCatalog
import com.example.data.local.StickerCatalogData
import com.example.data.local.TemplateCatalogData
import com.example.domain.model.AudioClip
import com.example.domain.model.CaptionAnimationPreset
import com.example.domain.model.CollageLayoutCatalog
import com.example.domain.model.ImageExportConfig
import com.example.domain.model.ImageExportFormat
import com.example.domain.model.Keyframe
import com.example.domain.model.KeyframeEasing
import com.example.domain.model.StickerCategory
import com.example.domain.model.TemplateCategory
import com.example.domain.model.TextOverlayClip
import com.example.domain.model.TrackType
import com.example.domain.model.TransitionType
import com.example.domain.model.VideoClip
import com.example.domain.model.VideoExportConfig
import com.example.domain.model.VideoProjectDocument
import com.example.domain.model.VideoQualityPreset
import com.example.domain.model.VideoResolutionPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MemeStudioUnitTest {

    @Test
    fun templates_coverAll12CategoriesAndAtLeast60EditableDocs() {
        val templates = TemplateCatalogData.builtInTemplates
        assertTrue("Expected >= 60 templates, got ${templates.size}", templates.size >= 60)
        val categoriesPresent = templates.map { it.category }.toSet()
        assertEquals(TemplateCategory.entries.toSet(), categoriesPresent)
        templates.forEach { tpl ->
            val doc = tpl.buildDocument()
            assertTrue("Template ${tpl.id} must have editable layers", doc.layers.isNotEmpty())
        }
    }

    @Test
    fun stickers_coverAll11Categories() {
        val stickers = StickerCatalogData.allStickers
        assertTrue(stickers.size >= 60)
        assertEquals(StickerCategory.entries.toSet(), stickers.map { it.category }.toSet())
    }

    @Test
    fun fontCatalog_autoSelectsTeluguAndHindiFallback() {
        assertEquals("noto_sans_telugu", FontCatalog.pickFontIdForText("anton", "ఇది మామూలు కాదు!"))
        assertEquals("noto_sans_devanagari", FontCatalog.pickFontIdForText("anton", "क्या बात है भाई!"))
        assertEquals("anton", FontCatalog.pickFontIdForText("anton", "CLASSIC MEME"))
    }

    @Test
    fun timelineEngine_addSplitTrimDuplicateFreezeAndDelete() {
        var proj = VideoProjectDocument()
        val clip = VideoClip(
            id = "c1",
            mediaPath = "/tmp/sample.mp4",
            displayName = "Clip 1",
            sourceDurationMs = 10_000L,
            trimStartMs = 0L,
            trimEndMs = 10_000L
        )
        proj = TimelineEngine.addVideoClip(proj, TrackType.MAIN_VIDEO, clip)
        assertEquals(10_000L, TimelineEngine.computeTotalDurationMs(proj))

        // Split at 4s
        proj = TimelineEngine.splitVideoClipAt(proj, "c1", 4_000L)
        val mainClips = proj.tracks.first { it.type == TrackType.MAIN_VIDEO }.videoClips
        assertEquals(2, mainClips.size)
        assertEquals(4_000L, mainClips[0].effectiveDurationMs)
        assertEquals(6_000L, mainClips[1].effectiveDurationMs)
        assertEquals(4_000L, mainClips[1].timelineStartMs)

        // Speed 2x halves duration
        proj = ClipManager.setSpeed(proj, mainClips[1].id, 2f)
        assertEquals(7_000L, TimelineEngine.computeTotalDurationMs(proj))

        // Trim first clip
        proj = TimelineEngine.trimVideoClip(proj, "c1", 1_000L, 4_000L)
        assertEquals(6_000L, TimelineEngine.computeTotalDurationMs(proj))

        // Freeze frame adds 2s
        proj = TimelineEngine.insertFreezeFrame(proj, "c1", 3_000L, 2_000L)
        assertEquals(8_000L, TimelineEngine.computeTotalDurationMs(proj))

        // Duplicate & Delete
        val beforeDup = proj.tracks.first { it.type == TrackType.MAIN_VIDEO }.videoClips.size
        proj = TimelineEngine.duplicateVideoClip(proj, "c1")
        assertEquals(beforeDup + 1, proj.tracks.first { it.type == TrackType.MAIN_VIDEO }.videoClips.size)

        proj = TimelineEngine.deleteVideoClip(proj, "c1")
        assertEquals(beforeDup, proj.tracks.first { it.type == TrackType.MAIN_VIDEO }.videoClips.size)
    }

    @Test
    fun timelineEngine_audioSplitAndMixerEnvelope() {
        var proj = VideoProjectDocument()
        val ac = AudioClip(
            id = "a1",
            mediaPath = "/tmp/bgm.mp3",
            displayName = "Beat",
            sourceDurationMs = 8_000L,
            trimStartMs = 0L,
            trimEndMs = 8_000L,
            timelineStartMs = 0L,
            volume = 1f,
            fadeInMs = 1_000L,
            fadeOutMs = 1_000L
        )
        proj = TimelineEngine.addAudioClip(proj, ac)
        assertEquals(0.5f, AudioMixer.effectiveVolumeAt(ac, 500L), 0.05f)
        assertEquals(1.0f, AudioMixer.effectiveVolumeAt(ac, 4_000L), 0.05f)
        assertEquals(0.5f, AudioMixer.effectiveVolumeAt(ac, 7_500L), 0.05f)
        assertEquals(0.0f, AudioMixer.effectiveVolumeAt(ac.copy(isMuted = true), 4_000L), 0.01f)

        proj = TimelineEngine.splitAudioClipAt(proj, "a1", 3_000L)
        val audioClips = proj.tracks.first { it.type == TrackType.AUDIO }.audioClips
        assertEquals(2, audioClips.size)
        assertEquals(3_000L, audioClips[0].effectiveDurationMs)
        assertEquals(5_000L, audioClips[1].effectiveDurationMs)
    }

    @Test
    fun keyframeAndTransitionEngine_interpolateSmoothly() {
        val kfs = listOf(
            Keyframe(timeOffsetMs = 0L, scale = 1f, opacity = 0f, easing = KeyframeEasing.LINEAR),
            Keyframe(timeOffsetMs = 1_000L, scale = 2f, opacity = 1f, easing = KeyframeEasing.LINEAR)
        )
        val mid = KeyframeEngine.interpolate(kfs, 500L)
        assertEquals(1.5f, mid.scale, 0.02f)
        assertEquals(0.5f, mid.opacity, 0.02f)

        val pop = KeyframeEngine.evaluateCaptionPreset(CaptionAnimationPreset.POP_IN, 0L, 2_000L)
        assertTrue(pop.scale < 0.6f)

        val trans = TransitionEngine.evaluateIn(TransitionType.CROSSFADE, 250L, 500L)
        assertTrue(trans.alpha in 0.4f..0.9f)
    }

    @Test
    fun undoRedoStack_worksAndRespectsBounds() {
        val stack = UndoRedoStack<Int>(maxHistory = 3)
        stack.pushUndoState(1)
        stack.pushUndoState(2)
        stack.pushUndoState(3)
        stack.pushUndoState(4)
        assertEquals(3, stack.undoCount)
        assertEquals(4, stack.undo(5))
        assertTrue(stack.canRedo)
        assertEquals(5, stack.redo(4))
        assertFalse(stack.canRedo)
    }

    @Test
    fun exportConfigs_estimateReasonableSizes() {
        val imgPng = ImageExportConfig(ImageExportFormat.PNG, 100)
        val imgWebp = ImageExportConfig(ImageExportFormat.WEBP, 80)
        assertTrue(imgPng.estimateSizeBytes(1080, 1080) > imgWebp.estimateSizeBytes(1080, 1080))

        val vid720 = VideoExportConfig(VideoResolutionPreset.HD_720P, 30, VideoQualityPreset.BALANCED)
        val vid1080 = VideoExportConfig(VideoResolutionPreset.FHD_1080P, 30, VideoQualityPreset.HIGH)
        assertTrue(vid1080.estimateSizeBytes(10_000L) > vid720.estimateSizeBytes(10_000L))
        assertEquals(1080, CanvasPresets.INSTAGRAM_SQUARE.widthPx)
    }

    @Test
    fun textOverlayClip_computesTimelineEnd() {
        val tc = TextOverlayClip(text = "Hello", timelineStartMs = 2_000L, durationMs = 3_500L)
        assertEquals(5_500L, tc.timelineEndMs)
    }

    @Test
    fun audioMixingMath_softLimitAndEnvelopeAndTrackFiltering() {
        // Linear below threshold
        assertEquals(0.5f, AudioMixingMath.softLimit(0.5f), 0.001f)
        // Soft-limited above threshold without exceeding 1.0
        val limitedPos = AudioMixingMath.softLimit(2.5f)
        assertTrue(limitedPos in 0.85f..1.0f)
        val limitedNeg = AudioMixingMath.softLimit(-2.5f)
        assertTrue(limitedNeg in -1.0f..-0.85f)

        // Envelope gain checks
        assertEquals(0f, AudioMixingMath.computeGainAtOffset(1f, true, 500L, 4_000L, 500L, 500L), 0.001f)
        assertEquals(0f, AudioMixingMath.computeGainAtOffset(1f, false, -10L, 4_000L, 500L, 500L), 0.001f)
        assertEquals(0.4f, AudioMixingMath.computeGainAtOffset(0.8f, false, 250L, 4_000L, 500L, 500L), 0.01f)
        assertEquals(0.8f, AudioMixingMath.computeGainAtOffset(0.8f, false, 2_000L, 4_000L, 500L, 500L), 0.01f)
        assertEquals(0.4f, AudioMixingMath.computeGainAtOffset(0.8f, false, 3_750L, 4_000L, 500L, 500L), 0.01f)

        // Collect exportable clips skips muted tracks and muted clips, sorts by timelineStartMs
        val bgm = AudioClip(
            id = "bgm", mediaPath = "/tmp/bgm.mp3", displayName = "BGM",
            sourceDurationMs = 5_000L, trimEndMs = 5_000L, timelineStartMs = 2_000L
        )
        val mutedClip = AudioClip(
            id = "m", mediaPath = "/tmp/m.mp3", displayName = "Muted",
            sourceDurationMs = 3_000L, trimEndMs = 3_000L, timelineStartMs = 0L, isMuted = true
        )
        val sfx = AudioClip(
            id = "sfx", mediaPath = "/tmp/sfx.mp3", displayName = "SFX",
            sourceDurationMs = 1_000L, trimEndMs = 1_000L, timelineStartMs = 500L
        )
        val tracks = VideoProjectDocument.defaultTracks().map { t ->
            when (t.type) {
                TrackType.AUDIO -> t.copy(audioClips = listOf(bgm, mutedClip))
                TrackType.SFX -> t.copy(audioClips = listOf(sfx))
                else -> t
            }
        }
        val doc = VideoProjectDocument(tracks = tracks)
        val exportable = AudioMixingMath.collectExportableAudioClips(doc)
        assertEquals(listOf("sfx", "bgm"), exportable.map { it.id })

        // Muting the whole SFX track excludes sfx
        val docMutedSfx = doc.copy(tracks = doc.tracks.map { if (it.type == TrackType.SFX) it.copy(isMuted = true) else it })
        assertEquals(listOf("bgm"), AudioMixingMath.collectExportableAudioClips(docMutedSfx).map { it.id })
    }

    @Test
    fun batchH_all64TemplatesHaveTeluguHindiAndEnglish() {
        val all = TemplateCatalogData.builtInTemplates
        assertEquals("Expected exact 71 built-in templates (64 + 7 creator styles)", 71, all.size)
        assertEquals(TemplateCategory.entries.size, all.map { it.category }.toSet().size)
        assertEquals(7, all.count { it.category == TemplateCategory.CREATOR_STYLES })
        assertTrue(all.any { it.languageHint == "TE" })
        assertTrue(all.any { it.languageHint == "HI" })
        assertTrue(all.any { it.languageHint == "EN" })
    }

    @Test
    fun batchH_collageCatalogCovers2Through9Photos() {
        for (count in 2..9) {
            val layouts = CollageLayoutCatalog.layoutsForCount(count)
            assertTrue("Expected layouts for $count photos", layouts.isNotEmpty())
            layouts.forEach { layout ->
                assertEquals(count, layout.slots.size)
                assertEquals(layout.id, CollageLayoutCatalog.byId(layout.id).id)
            }
        }
    }

    @Test
    fun batchH_defaultTracksIncludesOverlayVideoAndLegacyAutoCreatesMissingTrack() {
        val defaults = VideoProjectDocument.defaultTracks()
        assertTrue(
            "defaultTracks must include OVERLAY_VIDEO so PiP imports work",
            defaults.any { it.type == TrackType.OVERLAY_VIDEO }
        )

        // Simulate legacy project saved before OVERLAY_VIDEO existed
        val legacy = VideoProjectDocument(tracks = defaults.filterNot { it.type == TrackType.OVERLAY_VIDEO })
        val pip = VideoClip(
            id = "pip_legacy",
            mediaPath = "/tmp/pip.mp4",
            displayName = "PiP Clip",
            sourceDurationMs = 3_000L,
            trimEndMs = 3_000L,
            timelineStartMs = 1_000L
        )
        val updated = TimelineEngine.addVideoClip(legacy, TrackType.OVERLAY_VIDEO, pip)
        assertEquals(1, TimelineEngine.findActiveOverlaysAt(updated, 1_500L).size)
    }

    @Test
    fun batchH_textCaptionPresetsAnimateMotionAndTypewriter() {
        val slideStart = KeyframeEngine.evaluateCaptionPreset(CaptionAnimationPreset.SLIDE_UP, 0L, 2_000L)
        val slideMid = KeyframeEngine.evaluateCaptionPreset(CaptionAnimationPreset.SLIDE_UP, 1_000L, 2_000L)
        assertTrue("SLIDE_UP should offset downward at start", slideStart.translateYFraction > slideMid.translateYFraction)

        val typeStart = KeyframeEngine.evaluateCaptionPreset(CaptionAnimationPreset.TYPEWRITER, 100L, 2_000L)
        val typeEnd = KeyframeEngine.evaluateCaptionPreset(CaptionAnimationPreset.TYPEWRITER, 1_900L, 2_000L)
        assertTrue("TYPEWRITER should reveal progressively", typeStart.visibleCharFraction < typeEnd.visibleCharFraction)

        val bounceMid = KeyframeEngine.evaluateCaptionPreset(CaptionAnimationPreset.BOUNCE, 500L, 2_000L)
        assertTrue(bounceMid.scale > 0f && bounceMid.opacity > 0f)
    }

    @Test
    fun builtInSfxCatalog_synthesizes12NonSilentSoundEffects() {
        assertEquals(12, BuiltInSfxCatalog.all.size)
        BuiltInSfxCatalog.all.forEach { sfx ->
            val samples = BuiltInSfxCatalog.synthesizeSamples(sfx.id, sfx.durationMs)
            assertTrue("Expected samples for ${sfx.id}", samples.size > 1000)
            val peak = samples.maxOfOrNull { kotlin.math.abs(it.toInt()) } ?: 0
            assertTrue("Expected audible waveform for ${sfx.id}, got peak=$peak", peak > 500)
        }
    }

    @Test
    fun dialoguePresetCatalog_has36RegionalLinesWithValidFonts() {
        assertEquals(36, DialoguePresetCatalog.all.size)
        assertEquals(12, DialoguePresetCatalog.byLanguage("TE").size)
        assertEquals(12, DialoguePresetCatalog.byLanguage("HI").size)
        assertEquals(12, DialoguePresetCatalog.byLanguage("EN").size)
        val fontIds = FontCatalog.bundledFonts.map { it.id }.toSet()
        DialoguePresetCatalog.all.forEach { preset ->
            assertTrue("Preset ${preset.id} uses unknown font ${preset.fontId}", preset.fontId in fontIds)
            assertTrue(preset.text.isNotBlank())
        }
    }

    @Test
    fun backupManager_rejectsZipSlipTraversalEntries() {
        assertTrue(ProjectBackupManager.isSafeEntryName("backup_data.json"))
        assertTrue(ProjectBackupManager.isSafeEntryName("media/thumb_1.jpg"))
        assertFalse(ProjectBackupManager.isSafeEntryName("../evil.so"))
        assertFalse(ProjectBackupManager.isSafeEntryName("media/../../secret"))
        assertFalse(ProjectBackupManager.isSafeEntryName("/abs/path.png"))
        assertFalse(ProjectBackupManager.isSafeEntryName("\\windows\\path"))
    }

    @Test
    fun inlineHighlightParser_handlesPairedSpansLiteralTagsAndTokenToggle() {
        val literal = com.example.core.typography.InlineHighlightParser.parse("*Character")
        assertEquals("*Character", literal.plainText)
        assertTrue(literal.spans.isEmpty())

        val mixed = com.example.core.typography.InlineHighlightParser.parse("Come on *snacks are ready* bro")
        assertEquals("Come on snacks are ready bro", mixed.plainText)
        assertEquals(1, mixed.spans.size)
        assertEquals("snacks are ready", mixed.plainText.substring(mixed.spans[0].start, mixed.spans[0].end))

        val telugu = com.example.core.typography.InlineHighlightParser.parse("మన గ్యాంగ్ కి ఆ *విషయం*, ఇప్పుడే *అర్థమైంది..*")
        assertEquals(2, telugu.spans.size)
        assertEquals("విషయం", telugu.plainText.substring(telugu.spans[0].start, telugu.spans[0].end))
        assertEquals("అర్థమైంది..", telugu.plainText.substring(telugu.spans[1].start, telugu.spans[1].end))

        val wrapped = com.example.core.typography.InlineHighlightParser.toggleToken("Easy scene bro", 1)
        assertEquals("Easy *scene* bro", wrapped)
        val unwrapped = com.example.core.typography.InlineHighlightParser.toggleToken(wrapped, 1)
        assertEquals("Easy scene bro", unwrapped)
        val cleared = com.example.core.typography.InlineHighlightParser.clearHighlights("A *B C* D")
        assertEquals("A B C D", cleared)
    }

    @Test
    fun snapGuideEngine_snapsToCenterOtherLayersThirdsAndGridModes() {
        // 1. Snaps to canvas center within threshold
        val center = com.example.core.rendering.SnapGuideEngine.computeSnap(
            candidateX = 0.515f,
            candidateY = 0.488f,
            otherLayerCentersX = emptyList(),
            otherLayerCentersY = emptyList()
        )
        assertEquals(0.5f, center.snappedX, 0.0001f)
        assertEquals(0.5f, center.snappedY, 0.0001f)
        assertEquals(com.example.core.rendering.SnapTargetKind.CANVAS_CENTER, center.verticalGuides.single().kind)
        assertEquals(com.example.core.rendering.SnapTargetKind.CANVAS_CENTER, center.horizontalGuides.single().kind)

        // 2. Snaps to another layer's center when nearby
        val peer = com.example.core.rendering.SnapGuideEngine.computeSnap(
            candidateX = 0.21f,
            candidateY = 0.78f,
            otherLayerCentersX = listOf(0.20f),
            otherLayerCentersY = listOf(0.79f)
        )
        assertEquals(0.20f, peer.snappedX, 0.0001f)
        assertEquals(0.79f, peer.snappedY, 0.0001f)
        assertEquals(com.example.core.rendering.SnapTargetKind.OTHER_LAYER, peer.verticalGuides.single().kind)
        assertEquals(com.example.core.rendering.SnapTargetKind.OTHER_LAYER, peer.horizontalGuides.single().kind)

        // 3. Respects 4x4 grid quarters
        val grid4 = com.example.core.rendering.SnapGuideEngine.computeSnap(
            candidateX = 0.24f,
            candidateY = 0.76f,
            otherLayerCentersX = emptyList(),
            otherLayerCentersY = emptyList(),
            gridMode = com.example.core.rendering.CompositionGridMode.GRID_4X4
        )
        assertEquals(0.25f, grid4.snappedX, 0.0001f)
        assertEquals(0.75f, grid4.snappedY, 0.0001f)

        // 4. Outside threshold leaves coordinates unchanged with no guide lines
        val free = com.example.core.rendering.SnapGuideEngine.computeSnap(
            candidateX = 0.42f,
            candidateY = 0.58f,
            otherLayerCentersX = emptyList(),
            otherLayerCentersY = emptyList()
        )
        assertEquals(0.42f, free.snappedX, 0.0001f)
        assertEquals(0.58f, free.snappedY, 0.0001f)
        assertTrue(free.verticalGuides.isEmpty())
        assertTrue(free.horizontalGuides.isEmpty())

        // 5. Tie prefers CANVAS_CENTER over OTHER_LAYER
        val tie = com.example.core.rendering.SnapGuideEngine.computeSnap(
            candidateX = 0.5f,
            candidateY = 0.14f,
            otherLayerCentersX = listOf(0.5f),
            otherLayerCentersY = emptyList()
        )
        assertEquals(com.example.core.rendering.SnapTargetKind.CANVAS_CENTER, tie.verticalGuides.single().kind)
    }

    @Test
    fun textStylePreset_copyPastePreservesCaptionTextAndPosition() {
        val source = com.example.domain.model.TextLayer(
            name = "Top Glow",
            text = "Source *caption*",
            x = 0.5f,
            y = 0.12f,
            fontId = "noto_sans_telugu",
            fontSizePx = 58f,
            textColorHex = 0xFFFFFFFFL,
            highlightColorHex = 0xFFFFE02AL,
            strokeWidthPx = 4f,
            shadowEnabled = true,
            shadowRadiusPx = 22f,
            depth3dPx = 6f
        )
        val target = com.example.domain.model.TextLayer(
            name = "Bottom Line",
            text = "Keep my *own* words",
            x = 0.42f,
            y = 0.88f,
            fontId = "anton",
            fontSizePx = 40f,
            textColorHex = 0xFF00D2FFL,
            highlightColorHex = 0xFFFF5E7EL,
            strokeWidthPx = 12f
        )
        val copied = com.example.core.typography.TextStylePreset.fromLayer("Copied", source)
        val pasted = copied.applyTo(target)

        // Visual styling cloned
        assertEquals("noto_sans_telugu", pasted.fontId)
        assertEquals(58f, pasted.fontSizePx, 0.01f)
        assertEquals(0xFFFFFFFFL, pasted.textColorHex)
        assertEquals(0xFFFFE02AL, pasted.highlightColorHex)
        assertEquals(4f, pasted.strokeWidthPx, 0.01f)
        assertEquals(22f, pasted.shadowRadiusPx, 0.01f)
        assertEquals(6f, pasted.depth3dPx, 0.01f)

        // Identity, caption text, and canvas position preserved
        assertEquals(target.id, pasted.id)
        assertEquals("Keep my *own* words", pasted.text)
        assertEquals(0.42f, pasted.x, 0.001f)
        assertEquals(0.88f, pasted.y, 0.001f)
    }

    @Test
    fun cropGeometry_hitTestPrioritizesCornersThenEdgesThenMove() {
        val rect = com.example.core.rendering.NormalizedCropRect(0.2f, 0.2f, 0.8f, 0.8f)
        val w = 400f
        val h = 400f
        val cornerR = 36f
        val edgeT = 28f

        // Corners
        assertEquals(
            com.example.core.rendering.CropDragHandle.TOP_LEFT,
            com.example.core.rendering.CropGeometry.hitTestHandle(80f, 80f, rect, w, h, cornerR, edgeT)
        )
        assertEquals(
            com.example.core.rendering.CropDragHandle.BOTTOM_RIGHT,
            com.example.core.rendering.CropGeometry.hitTestHandle(320f, 320f, rect, w, h, cornerR, edgeT)
        )
        // Edge midpoints (must resolve strictly to the edge, NOT a corner!)
        assertEquals(
            com.example.core.rendering.CropDragHandle.LEFT,
            com.example.core.rendering.CropGeometry.hitTestHandle(82f, 200f, rect, w, h, cornerR, edgeT)
        )
        assertEquals(
            com.example.core.rendering.CropDragHandle.RIGHT,
            com.example.core.rendering.CropGeometry.hitTestHandle(322f, 200f, rect, w, h, cornerR, edgeT)
        )
        assertEquals(
            com.example.core.rendering.CropDragHandle.TOP,
            com.example.core.rendering.CropGeometry.hitTestHandle(200f, 78f, rect, w, h, cornerR, edgeT)
        )
        assertEquals(
            com.example.core.rendering.CropDragHandle.BOTTOM,
            com.example.core.rendering.CropGeometry.hitTestHandle(200f, 322f, rect, w, h, cornerR, edgeT)
        )
        // Outer edge at 0f with touch slightly outside photo (-10px) must still grab LEFT edge!
        val full = com.example.core.rendering.NormalizedCropRect(0f, 0f, 1f, 1f)
        assertEquals(
            com.example.core.rendering.CropDragHandle.LEFT,
            com.example.core.rendering.CropGeometry.hitTestHandle(-10f, 200f, full, w, h, cornerR, edgeT)
        )
        // Inside box -> MOVE
        assertEquals(
            com.example.core.rendering.CropDragHandle.MOVE,
            com.example.core.rendering.CropGeometry.hitTestHandle(200f, 200f, rect, w, h, cornerR, edgeT)
        )
        // Outside box -> NONE
        assertEquals(
            com.example.core.rendering.CropDragHandle.NONE,
            com.example.core.rendering.CropGeometry.hitTestHandle(10f, 200f, rect, w, h, cornerR, edgeT)
        )
    }

    @Test
    fun cropGeometry_edgeDraggingMovesOnlySelectedEdgeWithoutPushingOpposite() {
        val start = com.example.core.rendering.NormalizedCropRect(0.2f, 0.25f, 0.75f, 0.8f)

        // Dragging LEFT past RIGHT - MIN_SPAN must clamp LEFT and keep RIGHT fixed at 0.75f
        val leftHard = com.example.core.rendering.CropGeometry.applyDrag(
            start, com.example.core.rendering.CropDragHandle.LEFT, dxNorm = 0.9f, dyNorm = 0.4f
        )
        assertEquals(0.75f - com.example.core.rendering.CropGeometry.MIN_SPAN, leftHard.left, 0.001f)
        assertEquals(0.75f, leftHard.right, 0.001f)
        assertEquals(start.top, leftHard.top, 0.001f)
        assertEquals(start.bottom, leftHard.bottom, 0.001f)

        // Dragging TOP only affects TOP
        val topMove = com.example.core.rendering.CropGeometry.applyDrag(
            start, com.example.core.rendering.CropDragHandle.TOP, dxNorm = 0.3f, dyNorm = -0.1f
        )
        assertEquals(0.15f, topMove.top, 0.001f)
        assertEquals(start.bottom, topMove.bottom, 0.001f)
        assertEquals(start.left, topMove.left, 0.001f)
        assertEquals(start.right, topMove.right, 0.001f)

        // MOVE preserves width & height and clamps cleanly inside [0, 1]
        val moved = com.example.core.rendering.CropGeometry.applyDrag(
            start, com.example.core.rendering.CropDragHandle.MOVE, dxNorm = 0.5f, dyNorm = -0.5f
        )
        assertEquals(start.width, moved.width, 0.001f)
        assertEquals(start.height, moved.height, 0.001f)
        assertEquals(1f, moved.right, 0.001f)
        assertEquals(0f, moved.top, 0.001f)
    }

    @Test
    fun cropGeometry_rotationAndFlipRoundTripAllCombinations() {
        val sample = com.example.core.rendering.NormalizedCropRect(0.12f, 0.2f, 0.78f, 0.9f)
        for (turns in 0..3) {
            for (flipH in listOf(false, true)) {
                for (flipV in listOf(false, true)) {
                    val screen = com.example.core.rendering.CropGeometry.sourceCropToScreenRect(
                        sample, turns, flipH, flipV
                    )
                    val roundTrip = com.example.core.rendering.CropGeometry.screenRectToSourceCrop(
                        screen, turns, flipH, flipV
                    )
                    assertEquals("turns=$turns flipH=$flipH flipV=$flipV L", sample.left, roundTrip.left, 0.001f)
                    assertEquals("turns=$turns flipH=$flipH flipV=$flipV T", sample.top, roundTrip.top, 0.001f)
                    assertEquals("turns=$turns flipH=$flipH flipV=$flipV R", sample.right, roundTrip.right, 0.001f)
                    assertEquals("turns=$turns flipH=$flipH flipV=$flipV B", sample.bottom, roundTrip.bottom, 0.001f)
                }
            }
        }
    }

    @Test
    fun cropGeometry_aspectLockPreservesRatioOnCornerAndEdgeDrag() {
        val photoAspect = 2.0f // landscape 2:1 image
        val startSquare = com.example.core.rendering.NormalizedCropRect(0.25f, 0.0f, 0.75f, 1.0f)
        // Verify initial square check: width in pixels / height in pixels == 1.0
        val draggedCorner = com.example.core.rendering.CropGeometry.applyDrag(
            startRect = startSquare,
            handle = com.example.core.rendering.CropDragHandle.BOTTOM_RIGHT,
            dxNorm = -0.10f,
            dyNorm = -0.10f,
            lockedRatio = com.example.core.rendering.CropAspectLock.SQUARE.ratio,
            photoAspect = photoAspect
        )
        val sqRatio = (draggedCorner.width * photoAspect) / draggedCorner.height
        assertEquals(1.0f, sqRatio, 0.02f)
        assertTrue(draggedCorner.left >= 0f && draggedCorner.right <= 1f)
        assertTrue(draggedCorner.top >= 0f && draggedCorner.bottom <= 1f)

        val draggedEdge = com.example.core.rendering.CropGeometry.applyDrag(
            startRect = startSquare,
            handle = com.example.core.rendering.CropDragHandle.RIGHT,
            dxNorm = -0.12f,
            dyNorm = 0f,
            lockedRatio = com.example.core.rendering.CropAspectLock.SQUARE.ratio,
            photoAspect = photoAspect
        )
        val edgeRatio = (draggedEdge.width * photoAspect) / draggedEdge.height
        assertEquals(1.0f, edgeRatio, 0.02f)

        val wideStart = com.example.core.rendering.NormalizedCropRect(0.1f, 0.2f, 0.9f, 0.8f)
        val draggedWide = com.example.core.rendering.CropGeometry.applyDrag(
            startRect = wideStart,
            handle = com.example.core.rendering.CropDragHandle.TOP_LEFT,
            dxNorm = 0.08f,
            dyNorm = 0.05f,
            lockedRatio = com.example.core.rendering.CropAspectLock.LANDSCAPE_16_9.ratio,
            photoAspect = photoAspect
        )
        val wideRatio = (draggedWide.width * photoAspect) / draggedWide.height
        assertEquals(16f / 9f, wideRatio, 0.05f)
    }

    @Test
    fun cropGeometry_borderSnapAndOrientationFlipHelpers() {
        val base = com.example.core.rendering.NormalizedCropRect(0.05f, 0.05f, 0.95f, 0.95f)
        val snappedLeft = com.example.core.rendering.CropGeometry.applyDrag(
            startRect = base,
            handle = com.example.core.rendering.CropDragHandle.LEFT,
            dxNorm = -0.038f, // lands at 0.012 <= 0.02 threshold -> snaps flush to 0f
            dyNorm = 0f
        )
        assertEquals(0f, snappedLeft.left, 0.0001f)

        val snappedRight = com.example.core.rendering.CropGeometry.applyDrag(
            startRect = base,
            handle = com.example.core.rendering.CropDragHandle.RIGHT,
            dxNorm = 0.038f, // lands at 0.988 >= 0.98 threshold -> snaps flush to 1f
            dyNorm = 0f
        )
        assertEquals(1f, snappedRight.right, 0.0001f)

        assertEquals("1:1", com.example.core.rendering.CropGeometry.formatAspectLabel(1.0f))
        assertEquals("4:5", com.example.core.rendering.CropGeometry.formatAspectLabel(0.8f))
        assertEquals("5:4", com.example.core.rendering.CropGeometry.formatAspectLabel(1.25f))
        assertEquals("9:16", com.example.core.rendering.CropGeometry.formatAspectLabel(9f / 16f))
        assertEquals("16:9", com.example.core.rendering.CropGeometry.formatAspectLabel(16f / 9f))

        assertEquals("5:4", com.example.core.rendering.CropAspectLock.PORTRAIT_4_5.effectiveLabel(true))
        assertEquals(5f / 4f, com.example.core.rendering.CropAspectLock.PORTRAIT_4_5.effectiveRatio(true)!!, 0.001f)
        assertEquals(false, com.example.core.rendering.CropAspectLock.SQUARE.isFlippable)
    }
}
