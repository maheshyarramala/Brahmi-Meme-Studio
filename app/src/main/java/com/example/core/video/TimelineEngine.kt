package com.example.core.video

import com.example.core.common.newId
import com.example.domain.model.AudioClip
import com.example.domain.model.TextOverlayClip
import com.example.domain.model.TrackType
import com.example.domain.model.VideoClip
import com.example.domain.model.VideoProjectDocument
import com.example.domain.model.VideoTrack

/**
 * Pure deterministic multi-track TimelineEngine.
 * Handles duration computation, sequential packing, clip splitting, trimming,
 * duplication, reordering, deletion, freeze-frame insertion, and playhead hit testing.
 */
object TimelineEngine {

    fun computeTotalDurationMs(project: VideoProjectDocument): Long {
        var maxEnd = 0L
        project.tracks.forEach { track ->
            track.videoClips.forEach { maxEnd = maxOf(maxEnd, it.timelineEndMs) }
            track.textClips.forEach { maxEnd = maxOf(maxEnd, it.timelineEndMs) }
            track.audioClips.forEach { maxEnd = maxOf(maxEnd, it.timelineEndMs) }
        }
        return maxEnd
    }

    /** Returns the active main-track video clip and local media position (ms) for a timeline timestamp. */
    fun findActiveMainClipAt(project: VideoProjectDocument, timeMs: Long): Pair<VideoClip, Long>? {
        val mainTrack = project.tracks.firstOrNull { it.type == TrackType.MAIN_VIDEO } ?: return null
        val clip = mainTrack.videoClips.firstOrNull { timeMs >= it.timelineStartMs && timeMs < it.timelineEndMs }
            ?: mainTrack.videoClips.lastOrNull { timeMs >= it.timelineEndMs && it.timelineEndMs > 0L }?.let {
                if (timeMs == computeTotalDurationMs(project)) it else null
            } ?: return null
        val offsetTimeline = (timeMs - clip.timelineStartMs).coerceIn(0L, clip.effectiveDurationMs)
        val sourcePosMs = (clip.trimStartMs + (offsetTimeline * clip.speed).toLong())
            .coerceIn(clip.trimStartMs, clip.trimEndMs)
        return clip to sourcePosMs
    }

    fun findActiveOverlaysAt(project: VideoProjectDocument, timeMs: Long): List<VideoClip> {
        return project.tracks
            .filter { (it.type == TrackType.OVERLAY_IMAGE || it.type == TrackType.OVERLAY_VIDEO) && !it.isHidden }
            .flatMap { it.videoClips }
            .filter { timeMs >= it.timelineStartMs && timeMs <= it.timelineEndMs }
    }

    fun findActiveTextClipsAt(project: VideoProjectDocument, timeMs: Long): List<TextOverlayClip> {
        return project.tracks
            .filter { (it.type == TrackType.TEXT || it.type == TrackType.SUBTITLE) && !it.isHidden }
            .flatMap { it.textClips }
            .filter { timeMs >= it.timelineStartMs && timeMs <= it.timelineEndMs }
    }

    fun findActiveAudioClipsAt(project: VideoProjectDocument, timeMs: Long): List<AudioClip> {
        return project.tracks
            .filter { (it.type == TrackType.AUDIO || it.type == TrackType.SFX) && !it.isMuted }
            .flatMap { it.audioClips }
            .filter { !it.isMuted && timeMs >= it.timelineStartMs && timeMs <= it.timelineEndMs }
    }

    /** Packs main-video clips sequentially back-to-back with zero unintended gaps. */
    fun packMainTrack(clips: List<VideoClip>): List<VideoClip> {
        var cursor = 0L
        return clips.map { clip ->
            val positioned = clip.copy(timelineStartMs = cursor)
            cursor = positioned.timelineEndMs
            positioned
        }
    }

    /** Appends a video or image clip to the specified track type, auto-creating the track if absent. */
    fun addVideoClip(
        project: VideoProjectDocument,
        trackType: TrackType,
        clip: VideoClip
    ): VideoProjectDocument {
        val hasTrack = project.tracks.any { it.type == trackType }
        val baseTracks = if (hasTrack) {
            project.tracks
        } else {
            val insertAt = if (trackType == TrackType.OVERLAY_VIDEO) 1.coerceAtMost(project.tracks.size) else project.tracks.size
            project.tracks.toMutableList().apply {
                add(insertAt, VideoTrack(id = newId("trk"), type = trackType, label = trackType.label))
            }
        }
        val tracks = baseTracks.map { track ->
            if (track.type == trackType) {
                val updated = if (trackType == TrackType.MAIN_VIDEO) {
                    packMainTrack(track.videoClips + clip)
                } else {
                    track.videoClips + clip
                }
                track.copy(videoClips = updated)
            } else track
        }
        return project.copy(tracks = tracks)
    }

    /** Splits a video clip at a given timeline timestamp into two sequential editable clips. */
    fun splitVideoClipAt(
        project: VideoProjectDocument,
        clipId: String,
        splitTimeMs: Long
    ): VideoProjectDocument {
        val tracks = project.tracks.map { track ->
            val idx = track.videoClips.indexOfFirst { it.id == clipId }
            if (idx == -1) return@map track
            val clip = track.videoClips[idx]
            if (splitTimeMs <= clip.timelineStartMs + 150L || splitTimeMs >= clip.timelineEndMs - 150L) {
                return@map track
            }
            val elapsedTimeline = splitTimeMs - clip.timelineStartMs
            val splitSourceMs = (clip.trimStartMs + (elapsedTimeline * clip.speed).toLong())
                .coerceIn(clip.trimStartMs + 100L, clip.trimEndMs - 100L)
            val firstHalf = clip.copy(trimEndMs = splitSourceMs)
            val secondHalf = clip.copy(
                id = newId("vclip"),
                displayName = "${clip.displayName} (2)",
                trimStartMs = splitSourceMs,
                timelineStartMs = firstHalf.timelineEndMs
            )
            val mutable = track.videoClips.toMutableList()
            mutable.removeAt(idx)
            mutable.add(idx, secondHalf)
            mutable.add(idx, firstHalf)
            track.copy(
                videoClips = if (track.type == TrackType.MAIN_VIDEO) packMainTrack(mutable) else mutable
            )
        }
        return project.copy(tracks = tracks)
    }

    /** Trims start and end of a clip in source coordinates and re-packs main track if needed. */
    fun trimVideoClip(
        project: VideoProjectDocument,
        clipId: String,
        newTrimStartMs: Long,
        newTrimEndMs: Long
    ): VideoProjectDocument {
        val tracks = project.tracks.map { track ->
            val updated = track.videoClips.map { clip ->
                if (clip.id != clipId) clip else {
                    val safeStart = newTrimStartMs.coerceIn(0L, clip.sourceDurationMs - 200L)
                    val safeEnd = newTrimEndMs.coerceIn(safeStart + 200L, clip.sourceDurationMs)
                    clip.copy(trimStartMs = safeStart, trimEndMs = safeEnd)
                }
            }
            track.copy(
                videoClips = if (track.type == TrackType.MAIN_VIDEO) packMainTrack(updated) else updated
            )
        }
        return project.copy(tracks = tracks)
    }

    /** Inserts a 2-second freeze frame clip right after the specified timestamp. */
    fun insertFreezeFrame(
        project: VideoProjectDocument,
        clipId: String,
        freezeAtTimelineMs: Long,
        freezeDurationMs: Long = 2000L
    ): VideoProjectDocument {
        val tracks = project.tracks.map { track ->
            val idx = track.videoClips.indexOfFirst { it.id == clipId }
            if (idx == -1) return@map track
            val clip = track.videoClips[idx]
            val freezeClip = clip.copy(
                id = newId("frz"),
                displayName = "${clip.displayName} (Freeze)",
                isFreezeFrame = true,
                sourceDurationMs = freezeDurationMs,
                trimStartMs = 0L,
                trimEndMs = freezeDurationMs,
                speed = 1f,
                isMuted = true,
                timelineStartMs = freezeAtTimelineMs
            )
            val mutable = track.videoClips.toMutableList()
            mutable.add(idx + 1, freezeClip)
            track.copy(videoClips = if (track.type == TrackType.MAIN_VIDEO) packMainTrack(mutable) else mutable)
        }
        return project.copy(tracks = tracks)
    }

    fun duplicateVideoClip(project: VideoProjectDocument, clipId: String): VideoProjectDocument {
        val tracks = project.tracks.map { track ->
            val idx = track.videoClips.indexOfFirst { it.id == clipId }
            if (idx == -1) return@map track
            val orig = track.videoClips[idx]
            val copy = orig.copy(
                id = newId("vclip"),
                displayName = "${orig.displayName} Copy",
                timelineStartMs = orig.timelineEndMs
            )
            val mutable = track.videoClips.toMutableList()
            mutable.add(idx + 1, copy)
            track.copy(videoClips = if (track.type == TrackType.MAIN_VIDEO) packMainTrack(mutable) else mutable)
        }
        return project.copy(tracks = tracks)
    }

    fun moveVideoClip(project: VideoProjectDocument, clipId: String, deltaIndex: Int): VideoProjectDocument {
        val tracks = project.tracks.map { track ->
            val idx = track.videoClips.indexOfFirst { it.id == clipId }
            if (idx == -1) return@map track
            val targetIdx = (idx + deltaIndex).coerceIn(0, track.videoClips.lastIndex)
            if (targetIdx == idx) return@map track
            val mutable = track.videoClips.toMutableList()
            val item = mutable.removeAt(idx)
            mutable.add(targetIdx, item)
            track.copy(videoClips = if (track.type == TrackType.MAIN_VIDEO) packMainTrack(mutable) else mutable)
        }
        return project.copy(tracks = tracks)
    }

    fun deleteVideoClip(project: VideoProjectDocument, clipId: String): VideoProjectDocument {
        val tracks = project.tracks.map { track ->
            if (track.videoClips.none { it.id == clipId }) return@map track
            val remaining = track.videoClips.filterNot { it.id == clipId }
            track.copy(videoClips = if (track.type == TrackType.MAIN_VIDEO) packMainTrack(remaining) else remaining)
        }
        return project.copy(tracks = tracks)
    }

    fun addTextClip(project: VideoProjectDocument, clip: TextOverlayClip): VideoProjectDocument {
        val targetType = if (clip.isSubtitle) TrackType.SUBTITLE else TrackType.TEXT
        val baseTracks = if (project.tracks.any { it.type == targetType }) {
            project.tracks
        } else {
            project.tracks + VideoTrack(id = newId("trk"), type = targetType, label = targetType.label)
        }
        return project.copy(
            tracks = baseTracks.map { t ->
                if (t.type == targetType) t.copy(textClips = t.textClips + clip) else t
            }
        )
    }

    fun updateTextClip(project: VideoProjectDocument, clip: TextOverlayClip): VideoProjectDocument {
        return project.copy(
            tracks = project.tracks.map { t ->
                if (t.textClips.any { it.id == clip.id }) {
                    t.copy(textClips = t.textClips.map { if (it.id == clip.id) clip else it })
                } else t
            }
        )
    }

    fun deleteTextClip(project: VideoProjectDocument, clipId: String): VideoProjectDocument {
        return project.copy(
            tracks = project.tracks.map { t ->
                if (t.textClips.any { it.id == clipId }) {
                    t.copy(textClips = t.textClips.filterNot { it.id == clipId })
                } else t
            }
        )
    }

    fun addAudioClip(project: VideoProjectDocument, clip: AudioClip): VideoProjectDocument {
        val targetType = if (clip.isSfx) TrackType.SFX else TrackType.AUDIO
        val baseTracks = if (project.tracks.any { it.type == targetType }) {
            project.tracks
        } else {
            project.tracks + VideoTrack(id = newId("trk"), type = targetType, label = targetType.label)
        }
        return project.copy(
            tracks = baseTracks.map { t ->
                if (t.type == targetType) t.copy(audioClips = t.audioClips + clip) else t
            }
        )
    }

    fun splitAudioClipAt(
        project: VideoProjectDocument,
        clipId: String,
        splitTimeMs: Long
    ): VideoProjectDocument {
        val tracks = project.tracks.map { track ->
            val idx = track.audioClips.indexOfFirst { it.id == clipId }
            if (idx == -1) return@map track
            val clip = track.audioClips[idx]
            if (splitTimeMs <= clip.timelineStartMs + 150L || splitTimeMs >= clip.timelineEndMs - 150L) {
                return@map track
            }
            val splitSrc = clip.trimStartMs + (splitTimeMs - clip.timelineStartMs)
            val first = clip.copy(trimEndMs = splitSrc)
            val second = clip.copy(
                id = newId("aclip"),
                displayName = "${clip.displayName} (2)",
                trimStartMs = splitSrc,
                timelineStartMs = first.timelineEndMs
            )
            val mutable = track.audioClips.toMutableList()
            mutable.removeAt(idx)
            mutable.add(idx, second)
            mutable.add(idx, first)
            track.copy(audioClips = mutable)
        }
        return project.copy(tracks = tracks)
    }

    fun updateAudioClip(project: VideoProjectDocument, clip: AudioClip): VideoProjectDocument {
        return project.copy(
            tracks = project.tracks.map { t ->
                if (t.audioClips.any { it.id == clip.id }) {
                    t.copy(audioClips = t.audioClips.map { if (it.id == clip.id) clip else it })
                } else t
            }
        )
    }

    fun deleteAudioClip(project: VideoProjectDocument, clipId: String): VideoProjectDocument {
        return project.copy(
            tracks = project.tracks.map { t ->
                if (t.audioClips.any { it.id == clipId }) {
                    t.copy(audioClips = t.audioClips.filterNot { it.id == clipId })
                } else t
            }
        )
    }

    fun updateVideoClip(project: VideoProjectDocument, transform: (VideoClip) -> VideoClip, clipId: String): VideoProjectDocument {
        val tracks = project.tracks.map { track ->
            if (track.videoClips.none { it.id == clipId }) return@map track
            val updated = track.videoClips.map { if (it.id == clipId) transform(it) else it }
            track.copy(videoClips = if (track.type == TrackType.MAIN_VIDEO) packMainTrack(updated) else updated)
        }
        return project.copy(tracks = tracks)
    }
}
