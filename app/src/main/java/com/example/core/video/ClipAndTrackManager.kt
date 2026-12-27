package com.example.core.video

import com.example.domain.model.ImageFilterPreset
import com.example.domain.model.TransitionType
import com.example.domain.model.VideoClip
import com.example.domain.model.VideoProjectDocument

/** Clip-level mutations separated cleanly from TimelineEngine and UI state. */
object ClipManager {
    fun setSpeed(project: VideoProjectDocument, clipId: String, speed: Float): VideoProjectDocument =
        TimelineEngine.updateVideoClip(project, { it.copy(speed = speed.coerceIn(0.25f, 4f)) }, clipId)

    fun setVolume(project: VideoProjectDocument, clipId: String, volume: Float): VideoProjectDocument =
        TimelineEngine.updateVideoClip(project, { it.copy(volume = volume.coerceIn(0f, 2f)) }, clipId)

    fun toggleMute(project: VideoProjectDocument, clipId: String): VideoProjectDocument =
        TimelineEngine.updateVideoClip(project, { it.copy(isMuted = !it.isMuted) }, clipId)

    fun rotate90(project: VideoProjectDocument, clipId: String): VideoProjectDocument =
        TimelineEngine.updateVideoClip(project, { it.copy(rotationQuarterTurns = (it.rotationQuarterTurns + 1) % 4) }, clipId)

    fun flipHorizontal(project: VideoProjectDocument, clipId: String): VideoProjectDocument =
        TimelineEngine.updateVideoClip(project, { it.copy(flipHorizontal = !it.flipHorizontal) }, clipId)

    fun flipVertical(project: VideoProjectDocument, clipId: String): VideoProjectDocument =
        TimelineEngine.updateVideoClip(project, { it.copy(flipVertical = !it.flipVertical) }, clipId)

    fun setFilter(project: VideoProjectDocument, clipId: String, filter: ImageFilterPreset): VideoProjectDocument =
        TimelineEngine.updateVideoClip(project, { it.copy(filterPreset = filter) }, clipId)

    fun setAdjustments(
        project: VideoProjectDocument,
        clipId: String,
        brightness: Float? = null,
        contrast: Float? = null,
        saturation: Float? = null,
        blurRadius: Float? = null
    ): VideoProjectDocument = TimelineEngine.updateVideoClip(project, { clip ->
        clip.copy(
            brightness = brightness?.coerceIn(-1f, 1f) ?: clip.brightness,
            contrast = contrast?.coerceIn(0.3f, 2f) ?: clip.contrast,
            saturation = saturation?.coerceIn(0f, 2f) ?: clip.saturation,
            blurRadius = blurRadius?.coerceIn(0f, 20f) ?: clip.blurRadius
        )
    }, clipId)

    fun setTransition(
        project: VideoProjectDocument,
        clipId: String,
        transition: TransitionType,
        durationMs: Long = 500L
    ): VideoProjectDocument = TimelineEngine.updateVideoClip(project, {
        it.copy(transitionIn = transition, transitionDurationMs = durationMs.coerceIn(150L, 1500L))
    }, clipId)

    fun setFades(
        project: VideoProjectDocument,
        clipId: String,
        fadeInMs: Long,
        fadeOutMs: Long
    ): VideoProjectDocument = TimelineEngine.updateVideoClip(project, {
        it.copy(fadeInMs = fadeInMs.coerceIn(0L, 3000L), fadeOutMs = fadeOutMs.coerceIn(0L, 3000L))
    }, clipId)

    fun setCrop(
        project: VideoProjectDocument,
        clipId: String,
        left: Float,
        top: Float,
        right: Float,
        bottom: Float
    ): VideoProjectDocument = TimelineEngine.updateVideoClip(project, {
        it.copy(
            cropLeft = left.coerceIn(0f, 0.8f),
            cropTop = top.coerceIn(0f, 0.8f),
            cropRight = right.coerceIn(left + 0.1f, 1f),
            cropBottom = bottom.coerceIn(top + 0.1f, 1f)
        )
    }, clipId)

    fun findClip(project: VideoProjectDocument, clipId: String?): VideoClip? {
        if (clipId == null) return null
        return project.tracks.flatMap { it.videoClips }.firstOrNull { it.id == clipId }
    }
}

object TrackManager {
    fun toggleTrackMute(project: VideoProjectDocument, trackId: String): VideoProjectDocument =
        project.copy(tracks = project.tracks.map { if (it.id == trackId) it.copy(isMuted = !it.isMuted) else it })

    fun toggleTrackHidden(project: VideoProjectDocument, trackId: String): VideoProjectDocument =
        project.copy(tracks = project.tracks.map { if (it.id == trackId) it.copy(isHidden = !it.isHidden) else it })

    fun toggleTrackLock(project: VideoProjectDocument, trackId: String): VideoProjectDocument =
        project.copy(tracks = project.tracks.map { if (it.id == trackId) it.copy(isLocked = !it.isLocked) else it })
}
