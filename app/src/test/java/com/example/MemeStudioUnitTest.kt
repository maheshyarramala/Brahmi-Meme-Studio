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
        assertEquals("Expected exact 64 built-in templates", 64, all.size)
        assertEquals(12, all.map { it.category }.toSet().size)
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
}
