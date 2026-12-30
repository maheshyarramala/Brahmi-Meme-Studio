package com.example.core.video

import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.domain.model.AudioClip
import com.example.domain.model.TrackType
import com.example.domain.model.VideoProjectDocument
import com.example.domain.model.VoiceEffectPreset
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tanh

/**
 * Pure audio mixing specification & safe PCM envelope/DSP processor for Media3 Transformer.
 * Supports per-track volume, mute, trim, timeline start offset, fade-in, fade-out,
 * auto-ducking behind voice-overs/SFX, robot/echo DSP voice effects,
 * and soft-clipping limiter (tanh saturation) so overlapping music & SFX never distort.
 */
object AudioMixingMath {

    const val DEFAULT_DUCK_GAIN = 0.30f

    /**
     * Soft limiter preventing harsh digital clipping when mixing multiple overlapping audio tracks.
     */
    fun softLimit(sample: Float): Float {
        return if (sample in -0.85f..0.85f) sample else tanh(sample.toDouble()).toFloat().coerceIn(-1f, 1f)
    }

    /**
     * Computes the exact combined gain across an audio clip at a relative offset (ms).
     */
    fun computeGainAtOffset(
        clipVolume: Float,
        isMuted: Boolean,
        offsetMs: Long,
        durationMs: Long,
        fadeInMs: Long,
        fadeOutMs: Long
    ): Float {
        if (isMuted || offsetMs < 0L || offsetMs > durationMs) return 0f
        var gain = clipVolume.coerceIn(0f, 2f)
        if (fadeInMs > 0L && offsetMs < fadeInMs) {
            gain *= (offsetMs.toFloat() / fadeInMs.toFloat()).coerceIn(0f, 1f)
        }
        val rem = durationMs - offsetMs
        if (fadeOutMs > 0L && rem < fadeOutMs) {
            gain *= (rem.toFloat() / fadeOutMs.toFloat()).coerceIn(0f, 1f)
        }
        return gain
    }

    /** Collects timeline intervals where voice-overs or SFX should duck background music. */
    fun collectDuckWindows(project: VideoProjectDocument): List<LongRange> {
        return project.tracks
            .filter { (it.type == TrackType.AUDIO || it.type == TrackType.SFX) && !it.isMuted }
            .flatMap { it.audioClips }
            .filter { !it.isMuted && (it.isVoiceOver || it.isSfx) && it.effectiveDurationMs > 0L }
            .map { it.timelineStartMs..it.timelineEndMs }
    }

    /** Returns the ducking multiplier for music at [timelineMs]. */
    fun duckFactorAtTimelineMs(
        timelineMs: Long,
        duckWindows: List<LongRange>,
        enabled: Boolean,
        duckGain: Float = DEFAULT_DUCK_GAIN
    ): Float {
        if (!enabled || duckWindows.isEmpty()) return 1f
        return if (duckWindows.any { timelineMs in it }) duckGain.coerceIn(0.05f, 1f) else 1f
    }

    /** Returns all active, non-muted audio clips across AUDIO and SFX tracks sorted by timeline start. */
    fun collectExportableAudioClips(project: VideoProjectDocument): List<AudioClip> {
        return project.tracks
            .filter { (it.type == TrackType.AUDIO || it.type == TrackType.SFX) && !it.isMuted }
            .flatMap { it.audioClips }
            .filter { !it.isMuted && it.effectiveDurationMs > 0L }
            .sortedBy { it.timelineStartMs }
    }
}

/**
 * Media3 BaseAudioProcessor applying per-clip volume, fade-in, fade-out,
 * auto-ducking behind voice-overs/SFX, Robot/Echo DSP voice effects,
 * and soft clipping protection directly to 16-bit PCM frames during export.
 */
@UnstableApi
class EnvelopeGainAudioProcessor(
    private val clipVolume: Float,
    private val durationMs: Long,
    private val fadeInMs: Long,
    private val fadeOutMs: Long,
    private val clipTimelineStartMs: Long = 0L,
    private val duckWindows: List<LongRange> = emptyList(),
    private val autoDuckEnabled: Boolean = false,
    private val voiceEffect: VoiceEffectPreset = VoiceEffectPreset.NORMAL
) : BaseAudioProcessor() {

    private var framesProcessed: Long = 0L
    private var echoBuffer: FloatArray = FloatArray(0)
    private var echoCursor: Int = 0

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        return if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) {
            if (voiceEffect == VoiceEffectPreset.ECHO) {
                val delaySamples = ((inputAudioFormat.sampleRate * 0.18f).toInt().coerceAtLeast(1)) *
                    inputAudioFormat.channelCount.coerceAtLeast(1)
                echoBuffer = FloatArray(delaySamples)
                echoCursor = 0
            } else {
                echoBuffer = FloatArray(0)
            }
            inputAudioFormat
        } else {
            AudioProcessor.AudioFormat.NOT_SET
        }
    }

    @Suppress("OVERRIDE_DEPRECATION")
    override fun onFlush() {
        framesProcessed = 0L
        echoBuffer.fill(0f)
        echoCursor = 0
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining == 0) return

        val sampleRate = inputAudioFormat.sampleRate.coerceAtLeast(1)
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val out = replaceOutputBuffer(remaining)

        while (inputBuffer.remaining() >= channels * 2) {
            val currentMs = (framesProcessed * 1000L) / sampleRate
            val envGain = AudioMixingMath.computeGainAtOffset(
                clipVolume = clipVolume,
                isMuted = false,
                offsetMs = currentMs,
                durationMs = durationMs,
                fadeInMs = fadeInMs,
                fadeOutMs = fadeOutMs
            )
            val duck = AudioMixingMath.duckFactorAtTimelineMs(
                timelineMs = clipTimelineStartMs + currentMs,
                duckWindows = duckWindows,
                enabled = autoDuckEnabled
            )
            val totalGain = envGain * duck
            val robotMod = if (voiceEffect == VoiceEffectPreset.ROBOT) {
                sin(2.0 * PI * 170.0 * framesProcessed / sampleRate).toFloat()
            } else 1f

            repeat(channels) {
                var sample = inputBuffer.short.toFloat() / 32768f
                when (voiceEffect) {
                    VoiceEffectPreset.ROBOT -> {
                        sample *= robotMod
                    }
                    VoiceEffectPreset.ECHO -> {
                        if (echoBuffer.isNotEmpty()) {
                            val delayed = echoBuffer[echoCursor]
                            val mixed = sample + delayed * 0.42f
                            echoBuffer[echoCursor] = (sample + delayed * 0.36f).coerceIn(-1f, 1f)
                            echoCursor = (echoCursor + 1) % echoBuffer.size
                            sample = mixed
                        }
                    }
                    else -> {}
                }
                val scaled = AudioMixingMath.softLimit(sample * totalGain)
                out.putShort((scaled * 32767f).roundToInt().coerceIn(-32768, 32767).toShort())
            }
            framesProcessed++
        }
        inputBuffer.position(inputBuffer.limit())
        out.flip()
    }
}
