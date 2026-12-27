package com.example.core.audio

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

data class BuiltInSfx(
    val id: String,
    val label: String,
    val durationMs: Long,
    val category: String
)

data class GeneratedSfxAsset(
    val file: File,
    val durationMs: Long,
    val waveformPeaks: List<Float>
)

/**
 * 100% offline procedural PCM WAV synthesizer providing 12 classic reaction sound effects.
 * Zero bundled binary bloat, zero network calls, royalty-free, and cached locally after first use.
 */
object BuiltInSfxCatalog {
    private const val SAMPLE_RATE = 22050

    val all: List<BuiltInSfx> = listOf(
        BuiltInSfx("vine_boom", "Vine Boom", 1100L, "Punch"),
        BuiltInSfx("rimshot", "Ba-Dum-Tss", 950L, "Comedy"),
        BuiltInSfx("record_scratch", "Scratch", 650L, "Comedy"),
        BuiltInSfx("dramatic_sting", "Dramatic", 1200L, "Drama"),
        BuiltInSfx("airhorn", "Airhorn", 900L, "Hype"),
        BuiltInSfx("beep_censor", "Beep!", 550L, "Comedy"),
        BuiltInSfx("cash_ding", "Cash Ding", 700L, "Accent"),
        BuiltInSfx("whoosh", "Whoosh", 480L, "Trans"),
        BuiltInSfx("pop", "Pop", 180L, "Accent"),
        BuiltInSfx("sad_trombone", "Fail Horn", 1600L, "Drama"),
        BuiltInSfx("error_buzz", "Buzz!", 500L, "Comedy"),
        BuiltInSfx("victory_chime", "Win Chime", 1050L, "Hype")
    )

    suspend fun ensureSfxFile(context: Context, sfx: BuiltInSfx): GeneratedSfxAsset =
        withContext(Dispatchers.IO) {
            val dir = File(context.filesDir, "builtin_sfx").apply { mkdirs() }
            val outFile = File(dir, "${sfx.id}.wav")
            val samples = synthesizeSamples(sfx.id, sfx.durationMs)
            if (!outFile.exists() || outFile.length() < 100L) {
                writeWav(outFile, samples, SAMPLE_RATE)
            }
            GeneratedSfxAsset(
                file = outFile,
                durationMs = sfx.durationMs,
                waveformPeaks = computePeaks(samples, 36)
            )
        }

    fun synthesizeSamples(id: String, durationMs: Long): ShortArray {
        val count = ((SAMPLE_RATE * durationMs) / 1000L).toInt().coerceAtLeast(256)
        val out = ShortArray(count)
        val rng = Random(id.hashCode())
        var phase = 0.0
        var phase2 = 0.0

        for (i in 0 until count) {
            val t = i.toDouble() / SAMPLE_RATE.toDouble()
            val normT = i.toDouble() / count.toDouble()
            val sample: Double = when (id) {
                "vine_boom" -> {
                    val freq = 115.0 * exp(-t * 4.2) + 34.0
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val env = exp(-t * 3.1) * (1.0 - exp(-t * 240.0))
                    val raw = sin(phase) * 1.65
                    (raw / (1.0 + abs(raw) * 0.65)) * env * 1.35
                }
                "rimshot" -> {
                    when {
                        t < 0.18 -> {
                            val lt = t
                            val f = 180.0 * exp(-lt * 8.0) + 90.0
                            phase += 2.0 * PI * f / SAMPLE_RATE
                            (sin(phase) * 0.7 + (rng.nextDouble() - 0.5) * 0.4) * exp(-lt * 18.0)
                        }
                        t in 0.22..0.42 -> {
                            val lt = t - 0.22
                            val f = 140.0 * exp(-lt * 7.0) + 72.0
                            phase += 2.0 * PI * f / SAMPLE_RATE
                            (sin(phase) * 0.8 + (rng.nextDouble() - 0.5) * 0.5) * exp(-lt * 16.0)
                        }
                        t > 0.46 -> {
                            val lt = t - 0.46
                            (rng.nextDouble() * 2.0 - 1.0) * 0.55 * exp(-lt * 5.2)
                        }
                        else -> 0.0
                    }
                }
                "record_scratch" -> {
                    val sweep = 1800.0 - 1500.0 * sin(normT * PI * 3.0)
                    phase += 2.0 * PI * sweep.coerceAtLeast(180.0) / SAMPLE_RATE
                    val env = sin(normT * PI)
                    (sin(phase) * 0.6 + (rng.nextDouble() - 0.5) * 0.5) * env
                }
                "dramatic_sting" -> {
                    val env = exp(-t * 2.2) * (1.0 - exp(-t * 120.0))
                    val chord = sin(2 * PI * 110.0 * t) + sin(2 * PI * 116.54 * t) + 0.6 * sin(2 * PI * 164.8 * t) + 0.4 * sin(2 * PI * 220.0 * t)
                    (chord / 3.0) * env
                }
                "airhorn" -> {
                    val env = (1.0 - exp(-t * 90.0)) * if (normT > 0.82) (1.0 - normT) / 0.18 else 1.0
                    val f1 = 440.0 + sin(t * 24.0) * 3.0
                    val f2 = 554.37
                    val f3 = 659.25
                    val saw1 = 2.0 * ((t * f1) % 1.0) - 1.0
                    val saw2 = 2.0 * ((t * f2) % 1.0) - 1.0
                    val saw3 = 2.0 * ((t * f3) % 1.0) - 1.0
                    ((saw1 + saw2 + saw3) / 3.5) * env
                }
                "beep_censor" -> {
                    val env = if (normT < 0.03) normT / 0.03 else if (normT > 0.96) (1.0 - normT) / 0.04 else 1.0
                    sin(2 * PI * 1000.0 * t) * env * 0.65
                }
                "cash_ding" -> {
                    val env1 = exp(-t * 4.8)
                    val s1 = sin(2 * PI * 2093.0 * t) * 0.5 + sin(2 * PI * 3135.96 * t) * 0.35
                    val s2 = if (t > 0.07) {
                        val lt = t - 0.07
                        sin(2 * PI * 2637.0 * lt) * 0.55 * exp(-lt * 4.2)
                    } else 0.0
                    (s1 * env1 + s2).coerceIn(-1.0, 1.0)
                }
                "whoosh" -> {
                    val env = sin(normT * PI)
                    val mod = 0.3 + 0.7 * sin(normT * PI)
                    (rng.nextDouble() * 2.0 - 1.0) * env * mod * 0.55
                }
                "pop" -> {
                    val f = 680.0 * exp(-t * 28.0) + 120.0
                    phase += 2.0 * PI * f / SAMPLE_RATE
                    sin(phase) * exp(-t * 26.0) * 0.9
                }
                "sad_trombone" -> {
                    val freq = when {
                        t < 0.38 -> 293.66
                        t < 0.76 -> 277.18
                        t < 1.14 -> 261.63
                        else -> 246.94 - (t - 1.14) * 18.0 + sin(t * 28.0) * 4.5
                    }
                    phase += 2.0 * PI * freq / SAMPLE_RATE
                    val env = if (normT > 0.88) (1.0 - normT) / 0.12 else 0.88
                    (sin(phase) * 0.65 + sin(phase * 2.0) * 0.25 + sin(phase * 3.0) * 0.1) * env * 0.8
                }
                "error_buzz" -> {
                    val sq1 = if (sin(2 * PI * 145.0 * t) >= 0) 0.45 else -0.45
                    val sq2 = if (sin(2 * PI * 155.0 * t) >= 0) 0.35 else -0.35
                    val env = if (t in 0.18..0.24) 0.0 else 1.0
                    (sq1 + sq2) * env * 0.65
                }
                "victory_chime" -> {
                    val f = when {
                        t < 0.16 -> 523.25
                        t < 0.32 -> 659.25
                        t < 0.48 -> 783.99
                        else -> 1046.50
                    }
                    phase2 += 2.0 * PI * f / SAMPLE_RATE
                    val env = exp(-((t % 0.16).takeIf { t < 0.48 } ?: (t - 0.48)) * 4.2)
                    (sin(phase2) * 0.65 + sin(phase2 * 2.0) * 0.2) * env
                }
                else -> 0.0
            }
            out[i] = (sample.coerceIn(-1.0, 1.0) * 32000.0).toInt().toShort()
        }
        return out
    }

    private fun computePeaks(samples: ShortArray, buckets: Int): List<Float> {
        if (samples.isEmpty()) return List(buckets) { 0.2f }
        val step = (samples.size / buckets).coerceAtLeast(1)
        val raw = FloatArray(buckets) { idx ->
            val start = idx * step
            val end = minOf(samples.size, start + step)
            var peak = 0
            for (j in start until end) {
                val a = abs(samples[j].toInt())
                if (a > peak) peak = a
            }
            peak / 32768f
        }
        val maxVal = raw.maxOrNull()?.coerceAtLeast(0.05f) ?: 1f
        return raw.map { (it / maxVal).coerceIn(0.12f, 1f) }
    }

    private fun writeWav(file: File, samples: ShortArray, sampleRate: Int) {
        val dataSize = samples.size * 2
        FileOutputStream(file).use { out ->
            val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            header.put("RIFF".toByteArray())
            header.putInt(36 + dataSize)
            header.put("WAVE".toByteArray())
            header.put("fmt ".toByteArray())
            header.putInt(16)
            header.putShort(1.toShort())
            header.putShort(1.toShort())
            header.putInt(sampleRate)
            header.putInt(sampleRate * 2)
            header.putShort(2.toShort())
            header.putShort(16.toShort())
            header.put("data".toByteArray())
            header.putInt(dataSize)
            out.write(header.array())

            val pcm = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
            samples.forEach { pcm.putShort(it) }
            out.write(pcm.array())
        }
    }
}
