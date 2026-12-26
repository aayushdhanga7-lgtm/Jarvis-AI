package com.jarvis.assistant.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.sqrt

data class VoiceMatchResult(
    val matched: Boolean,
    val score: Float,
    val reason: String
)

/**
 * Lightweight on-device acoustic voiceprint gate ("Owner Voice Lock").
 *
 * Extracts a normalized 19-dimensional spectral + pitch + ZCR voiceprint strictly on-device
 * using 16kHz PCM audio and compares speakers via cosine similarity.
 *
 * Honesty note: This is a lightweight acoustic convenience lock for personalization —
 * NOT bank-grade cryptographic or biometric authentication.
 */
object OwnerVoiceLock {

    const val SAMPLE_RATE = 16000
    const val REQUIRED_SAMPLES = 3
    private const val ENROLL_DURATION_MS = 2600L
    private const val VERIFY_DURATION_MS = 1800L

    // Log-spaced formant & fundamental bands covering ~85Hz to ~4200Hz
    private val BAND_FREQS_HZ = floatArrayOf(
        95f, 125f, 160f, 205f, 260f, 330f, 420f, 540f,
        690f, 880f, 1120f, 1430f, 1820f, 2320f, 2950f, 3800f
    )
    private const val FEATURE_DIM = 19 // 16 bands + ZCR + spectral centroid + pitch proxy

    /**
     * Records a short 16kHz PCM clip from the microphone under MicrophoneCoordinator ownership
     * and extracts its normalized acoustic voiceprint vector.
     */
    @SuppressLint("MissingPermission")
    suspend fun captureSample(durationMs: Long = ENROLL_DURATION_MS): Result<FloatArray> =
        withContext(Dispatchers.IO) {
            val acquired = MicrophoneCoordinator.acquire(MicOwner.VOICE_ENROLL)
            if (!acquired) {
                return@withContext Result.failure(IllegalStateException("Microphone is currently busy. Stop live voice first."))
            }
            var recorder: AudioRecord? = null
            try {
                val minBuf = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                if (minBuf <= 0) {
                    return@withContext Result.failure(IllegalStateException("AudioRecord buffer initialization failed."))
                }
                val totalBytesTarget = ((SAMPLE_RATE * 2) * (durationMs / 1000.0)).toInt()
                val readBuf = ByteArray(maxOf(minBuf, 3200))
                val collected = ByteArray(totalBytesTarget)

                recorder = AudioRecord(
                    MediaRecorder.AudioSource.VOICE_RECOGNITION,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuf * 2, 8192)
                )
                if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                    return@withContext Result.failure(IllegalStateException("Microphone unavailable. Check permission."))
                }
                recorder.startRecording()

                var offset = 0
                while (offset < totalBytesTarget) {
                    val toRead = minOf(readBuf.size, totalBytesTarget - offset)
                    val read = recorder.read(readBuf, 0, toRead)
                    if (read > 0) {
                        System.arraycopy(readBuf, 0, collected, offset, read)
                        offset += read
                    } else if (read < 0) {
                        return@withContext Result.failure(IllegalStateException("Microphone read failed ($read)."))
                    }
                }

                val vector = extractFeatureVector(collected)
                    ?: return@withContext Result.failure(IllegalArgumentException("Voice was too quiet. Speak clearly closer to the mic."))

                Result.success(vector)
            } catch (e: SecurityException) {
                Result.failure(IllegalStateException("Microphone permission required for Owner Voice Lock."))
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                try {
                    recorder?.stop()
                } catch (_: Exception) { }
                try {
                    recorder?.release()
                } catch (_: Exception) { }
                MicrophoneCoordinator.release(MicOwner.VOICE_ENROLL)
            }
        }

    suspend fun captureVerificationClip(): Result<FloatArray> = captureSample(VERIFY_DURATION_MS)

    /**
     * Extracts an L2-normalized 19-dimensional acoustic voiceprint from 16kHz signed 16-bit mono PCM.
     * Returns null when the clip contains insufficient vocal energy (silence / near-silence).
     */
    fun extractFeatureVector(pcm16: ByteArray, sampleRate: Int = SAMPLE_RATE): FloatArray? {
        val totalSamples = pcm16.size / 2
        if (totalSamples < 512) return null

        val samples = FloatArray(totalSamples) { idx ->
            val low = pcm16[idx * 2].toInt() and 0xFF
            val high = pcm16[idx * 2 + 1].toInt()
            ((high shl 8) or low).toShort().toFloat() / 32768f
        }

        // Frame size = 512 samples (32ms @ 16kHz), hop = 256 samples
        val frameSize = 512
        val hop = 256
        val bandAccum = DoubleArray(BAND_FREQS_HZ.size)
        var zcrAccum = 0.0
        var centroidAccum = 0.0
        var pitchAccum = 0.0
        var activeFrames = 0

        var start = 0
        while (start + frameSize <= samples.size) {
            var energy = 0.0
            var zeroCrossings = 0
            for (i in 0 until frameSize) {
                val s = samples[start + i].toDouble()
                energy += s * s
                if (i > 0 && ((samples[start + i - 1] >= 0f) != (samples[start + i] >= 0f))) {
                    zeroCrossings++
                }
            }
            val rms = sqrt(energy / frameSize)
            if (rms > 0.015) {
                activeFrames++
                zcrAccum += zeroCrossings.toDouble() / frameSize.toDouble()

                var weightedFreqSum = 0.0
                var totalMag = 1e-9
                for (b in BAND_FREQS_HZ.indices) {
                    val mag = goertzelMagnitude(samples, start, frameSize, BAND_FREQS_HZ[b], sampleRate)
                    val logMag = ln(1.0 + mag * 4.0)
                    bandAccum[b] += logMag
                    weightedFreqSum += BAND_FREQS_HZ[b] * mag
                    totalMag += mag
                }
                centroidAccum += (weightedFreqSum / totalMag) / 4000.0
                pitchAccum += estimatePitchProxy(samples, start, frameSize, sampleRate)
            }
            start += hop
        }

        if (activeFrames < 4) return null

        val raw = FloatArray(FEATURE_DIM)
        // Zero-center spectral shape so different vocal formant profiles separate cleanly
        // and overall volume differences do not distort cosine similarity.
        var bandMean = 0.0
        for (b in BAND_FREQS_HZ.indices) {
            bandAccum[b] /= activeFrames
            bandMean += bandAccum[b]
        }
        bandMean /= BAND_FREQS_HZ.size
        for (b in BAND_FREQS_HZ.indices) {
            raw[b] = ((bandAccum[b] - bandMean) * 2.0).toFloat()
        }
        raw[16] = (((zcrAccum / activeFrames) - 0.08) * 3.0).toFloat()
        raw[17] = (((centroidAccum / activeFrames) - 0.35) * 1.4).toFloat()
        raw[18] = (((pitchAccum / activeFrames) - 0.45) * 1.2).toFloat()

        return l2Normalize(raw)
    }

    /**
     * Averages multiple enrollment vectors and re-normalizes into one stable owner voiceprint.
     */
    fun mergeVoiceprints(samples: List<FloatArray>): FloatArray? {
        if (samples.isEmpty()) return null
        val dim = samples.first().size
        val sum = FloatArray(dim)
        var valid = 0
        for (vec in samples) {
            if (vec.size == dim) {
                for (i in 0 until dim) sum[i] += vec[i]
                valid++
            }
        }
        if (valid == 0) return null
        for (i in 0 until dim) sum[i] /= valid.toFloat()
        return l2Normalize(sum)
    }

    fun verifyCandidate(
        candidate: FloatArray,
        storedOwner: FloatArray,
        threshold: Float
    ): VoiceMatchResult {
        if (candidate.size != storedOwner.size || candidate.isEmpty()) {
            return VoiceMatchResult(false, 0f, "Voiceprint format mismatch. Please re-enroll.")
        }
        val score = cosineSimilarity(candidate, storedOwner).coerceIn(0f, 1f)
        val pct = (score * 100f).toInt()
        val reqPct = (threshold * 100f).toInt()
        return if (score >= threshold) {
            VoiceMatchResult(
                matched = true,
                score = score,
                reason = "Voice verified ($pct% match)"
            )
        } else {
            VoiceMatchResult(
                matched = false,
                score = score,
                reason = "Unrecognized voice ($pct% < $reqPct% threshold) — locked to owner."
            )
        }
    }

    fun cosineSimilarity(a: FloatArray, b: FloatArray): Float {
        if (a.size != b.size || a.isEmpty()) return 0f
        var dot = 0.0
        var magA = 0.0
        var magB = 0.0
        for (i in a.indices) {
            dot += a[i] * b[i]
            magA += a[i] * a[i]
            magB += b[i] * b[i]
        }
        val denom = sqrt(magA * magB)
        return if (denom <= 1e-9) 0f else (dot / denom).toFloat()
    }

    fun serializeVoiceprint(vector: FloatArray): String =
        vector.joinToString(",") { "%.6f".format(java.util.Locale.US, it) }

    fun deserializeVoiceprint(serialized: String): FloatArray? {
        if (serialized.isBlank()) return null
        val parts = serialized.split(",").mapNotNull { it.trim().toFloatOrNull() }
        return if (parts.size == FEATURE_DIM) parts.toFloatArray() else null
    }

    private fun l2Normalize(vec: FloatArray): FloatArray {
        var sumSq = 0.0
        for (v in vec) sumSq += v * v
        val norm = sqrt(sumSq).toFloat()
        if (norm <= 1e-7f) return vec
        return FloatArray(vec.size) { vec[it] / norm }
    }

    private fun goertzelMagnitude(
        samples: FloatArray,
        offset: Int,
        length: Int,
        freqHz: Float,
        sampleRate: Int
    ): Double {
        val omega = 2.0 * PI * freqHz / sampleRate
        val coeff = 2.0 * cos(omega)
        var sPrev = 0.0
        var sPrev2 = 0.0
        for (i in 0 until length) {
            val windowed = samples[offset + i] * (0.54 - 0.46 * cos(2.0 * PI * i / (length - 1)))
            val s = windowed + coeff * sPrev - sPrev2
            sPrev2 = sPrev
            sPrev = s
        }
        val power = sPrev2 * sPrev2 + sPrev * sPrev - coeff * sPrev * sPrev2
        return sqrt(abs(power)) / length
    }

    private fun estimatePitchProxy(
        samples: FloatArray,
        offset: Int,
        length: Int,
        sampleRate: Int
    ): Double {
        // Search lags corresponding to ~75Hz–360Hz human pitch
        val minLag = (sampleRate / 360).coerceAtLeast(10)
        val maxLag = (sampleRate / 75).coerceAtMost(length / 2)
        var bestLag = minLag
        var bestCorr = -1.0
        var lag = minLag
        while (lag <= maxLag) {
            var corr = 0.0
            var i = 0
            while (i < length - lag) {
                corr += samples[offset + i] * samples[offset + i + lag]
                i++
            }
            if (corr > bestCorr) {
                bestCorr = corr
                bestLag = lag
            }
            lag += 2
        }
        val freq = sampleRate.toDouble() / bestLag.toDouble()
        return ((freq - 75.0) / (360.0 - 75.0)).coerceIn(0.0, 1.0)
    }
}
