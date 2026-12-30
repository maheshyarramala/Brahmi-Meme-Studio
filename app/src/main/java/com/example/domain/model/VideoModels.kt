package com.example.domain.model

import com.example.core.common.newId

enum class TrackType(val label: String) {
    MAIN_VIDEO("Main Video"),
    OVERLAY_VIDEO("Video PiP"),
    OVERLAY_IMAGE("Image"),
    TEXT("Text"),
    SUBTITLE("Subtitle"),
    AUDIO("Music"),
    SFX("SFX")
}

enum class TransitionType(val label: String) {
    NONE("None"),
    CROSSFADE("Fade"),
    SLIDE_LEFT("Slide L"),
    SLIDE_RIGHT("Slide R"),
    ZOOM_IN("Zoom In"),
    DIP_BLACK("Dip Black")
}

enum class CaptionAnimationPreset(val label: String) {
    NONE("Static"),
    POP_IN("Pop In"),
    FADE("Fade"),
    SLIDE_UP("Slide Up"),
    BOUNCE("Bounce"),
    TYPEWRITER("Type"),
    ZOOM_PULSE("Pulse"),
    SHAKE("Shake"),
    ROTATE("Spin"),
    WORD_BY_WORD("Word")
}

enum class KeyframeEasing(val label: String) {
    LINEAR("Linear"),
    EASE_IN("Ease In"),
    EASE_OUT("Ease Out"),
    EASE_IN_OUT("Smooth")
}

enum class VoiceEffectPreset(val label: String, val pitchFactor: Float) {
    NORMAL("Normal", 1.0f),
    CHIPMUNK("Chipmunk", 1.55f),
    DEEP("Deep", 0.68f),
    ROBOT("Robot", 1.0f),
    ECHO("Echo", 1.0f)
}

data class Keyframe(
    val id: String = newId("kf"),
    val timeOffsetMs: Long,
    val x: Float = 0.5f,
    val y: Float = 0.5f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val easing: KeyframeEasing = KeyframeEasing.EASE_IN_OUT
)

data class VideoClip(
    val id: String = newId("vclip"),
    val mediaPath: String,
    val displayName: String,
    val isImageClip: Boolean = false,
    val isFreezeFrame: Boolean = false,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val timelineStartMs: Long = 0L,
    val speed: Float = 1f,               // 0.25f..4.0f
    val volume: Float = 1f,              // 0f..2f
    val isMuted: Boolean = false,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val rotationQuarterTurns: Int = 0,
    val flipHorizontal: Boolean = false,
    val flipVertical: Boolean = false,
    val brightness: Float = 0f,          // -1f..1f
    val contrast: Float = 1f,            // 0.3f..2f
    val saturation: Float = 1f,          // 0f..2f
    val blurRadius: Float = 0f,          // 0f..20f
    val filterPreset: ImageFilterPreset = ImageFilterPreset.NONE,
    val transitionIn: TransitionType = TransitionType.NONE,
    val transitionDurationMs: Long = 500L,
    val pipScale: Float = 1f,
    val pipX: Float = 0.5f,
    val pipY: Float = 0.5f,
    val pipCornerRadiusDp: Float = 10f,
    val pipBorderWidthDp: Float = 0f,
    val pipBorderColorHex: Long = 0xFFFFFFFFL,
    val pipShadowEnabled: Boolean = false,
    val opacity: Float = 1f,
    val cropLeft: Float = 0f,
    val cropTop: Float = 0f,
    val cropRight: Float = 1f,
    val cropBottom: Float = 1f,
    val chromaKeyEnabled: Boolean = false,
    val chromaKeyColorHex: Long = 0xFF00FF00L,
    val chromaKeySimilarity: Float = 0.28f,
    val keyframes: List<Keyframe> = emptyList()
) {
    /** Effective playback duration on the timeline after trimming and speed adjustment. */
    val effectiveDurationMs: Long
        get() {
            val trimmed = (trimEndMs - trimStartMs).coerceAtLeast(100L)
            return (trimmed / speed.coerceIn(0.25f, 4f)).toLong().coerceAtLeast(100L)
        }

    val timelineEndMs: Long
        get() = timelineStartMs + effectiveDurationMs
}

data class TextOverlayClip(
    val id: String = newId("tclip"),
    val text: String,
    val isSubtitle: Boolean = false,
    val timelineStartMs: Long = 0L,
    val durationMs: Long = 3000L,
    val x: Float = 0.5f,
    val y: Float = 0.16f,
    val scale: Float = 1f,
    val rotationDeg: Float = 0f,
    val opacity: Float = 1f,
    val fontId: String = "anton",
    val fontSizeSp: Float = 36f,
    val textColorHex: Long = 0xFFFFFFFF,
    val strokeColorHex: Long = 0xFF000000,
    val strokeWidthPx: Float = 6f,
    val backgroundColorHex: Long = 0x00000000,
    val shadowEnabled: Boolean = true,
    val animationPreset: CaptionAnimationPreset = CaptionAnimationPreset.POP_IN,
    val keyframes: List<Keyframe> = emptyList()
) {
    val timelineEndMs: Long
        get() = timelineStartMs + durationMs.coerceAtLeast(200L)
}

data class AudioClip(
    val id: String = newId("aclip"),
    val mediaPath: String,
    val displayName: String,
    val isSfx: Boolean = false,
    val sourceDurationMs: Long,
    val trimStartMs: Long = 0L,
    val trimEndMs: Long = sourceDurationMs,
    val timelineStartMs: Long = 0L,
    val volume: Float = 1f,
    val isMuted: Boolean = false,
    val fadeInMs: Long = 0L,
    val fadeOutMs: Long = 0L,
    val isLooping: Boolean = false,
    val voiceEffect: VoiceEffectPreset = VoiceEffectPreset.NORMAL,
    val isVoiceOver: Boolean = false,
    val waveformPeaks: List<Float> = emptyList()
) {
    val effectiveDurationMs: Long
        get() = (trimEndMs - trimStartMs).coerceAtLeast(100L)

    val timelineEndMs: Long
        get() = timelineStartMs + effectiveDurationMs
}

data class VideoTrack(
    val id: String = newId("trk"),
    val type: TrackType,
    val label: String = type.label,
    val isMuted: Boolean = false,
    val isLocked: Boolean = false,
    val isHidden: Boolean = false,
    val videoClips: List<VideoClip> = emptyList(),
    val textClips: List<TextOverlayClip> = emptyList(),
    val audioClips: List<AudioClip> = emptyList()
)

data class VideoProjectDocument(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val projectId: String = newId("vidproj"),
    val title: String = "Untitled Video Meme",
    val canvasPresetId: String = "ig_reels",
    val canvasWidthPx: Int = 1080,
    val canvasHeightPx: Int = 1920,
    val fps: Int = 30,
    val backgroundColorHex: Long = 0xFF0A0D14,
    val showSafeArea: Boolean = false,
    val safeAreaPreset: SafeAreaPreset = SafeAreaPreset.NONE,
    val blurredBgEnabled: Boolean = false,
    val autoDuckMusic: Boolean = false,
    val beatMarkersMs: List<Long> = emptyList(),
    val tracks: List<VideoTrack> = defaultTracks()
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1

        fun defaultTracks(): List<VideoTrack> = listOf(
            VideoTrack(id = "trk_main", type = TrackType.MAIN_VIDEO, label = "Main Video"),
            VideoTrack(id = "trk_overlay_vid", type = TrackType.OVERLAY_VIDEO, label = "Video PiP"),
            VideoTrack(id = "trk_overlay_img", type = TrackType.OVERLAY_IMAGE, label = "Overlay"),
            VideoTrack(id = "trk_text", type = TrackType.TEXT, label = "Text"),
            VideoTrack(id = "trk_subtitle", type = TrackType.SUBTITLE, label = "Subtitles"),
            VideoTrack(id = "trk_audio", type = TrackType.AUDIO, label = "Music"),
            VideoTrack(id = "trk_sfx", type = TrackType.SFX, label = "SFX")
        )
    }
}
