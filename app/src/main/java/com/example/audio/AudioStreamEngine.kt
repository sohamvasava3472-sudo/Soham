package com.example.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.media.audiofx.NoiseSuppressor
import android.util.Log
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.math.sqrt

private const val TAG = "AudioStreamEngine"

object AudioConstants {
    const val INPUT_SAMPLE_RATE = 16_000
    const val OUTPUT_SAMPLE_RATE = 24_000
    const val INPUT_FRAME_SAMPLES = 640 // 40ms @ 16kHz
    const val INPUT_FRAME_BYTES = INPUT_FRAME_SAMPLES * 2
}

class AudioStreamEngine {

    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var noiseSuppressor: NoiseSuppressor? = null

    @Volatile
    private var isPlayingAudio: Boolean = false

    fun createInputRecorder(): AudioRecord? {
        val minBuf = AudioRecord.getMinBufferSize(
            AudioConstants.INPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(AudioConstants.INPUT_FRAME_BYTES * 4)

        return try {
            @SuppressLint("MissingPermission")
            val recorder = AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                AudioConstants.INPUT_SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBuf,
            )
            if (recorder.state != AudioRecord.STATE_INITIALIZED) {
                recorder.release()
                @SuppressLint("MissingPermission")
                val fallback = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    AudioConstants.INPUT_SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    minBuf,
                )
                if (fallback.state != AudioRecord.STATE_INITIALIZED) {
                    fallback.release()
                    return null
                }
                attachEffects(fallback.audioSessionId)
                fallback
            } else {
                attachEffects(recorder.audioSessionId)
                recorder
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to initialize AudioRecord", e)
            null
        }
    }

    private fun attachEffects(audioSessionId: Int) {
        releaseEffects()
        try {
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(audioSessionId)?.apply {
                    enabled = true
                }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(audioSessionId)?.apply {
                    enabled = true
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Audio effects unavailable: ${e.message}")
        }
    }

    private fun releaseEffects() {
        try {
            echoCanceler?.release()
            noiseSuppressor?.release()
        } catch (_: Exception) {
        }
        echoCanceler = null
        noiseSuppressor = null
    }

    fun ensureOutputTrack(): AudioTrack {
        val existing = audioTrack
        if (existing != null && existing.state == AudioTrack.STATE_INITIALIZED) {
            if (existing.playState != AudioTrack.PLAYSTATE_PLAYING) {
                existing.play()
            }
            return existing
        }

        val minBuf = AudioTrack.getMinBufferSize(
            AudioConstants.OUTPUT_SAMPLE_RATE,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        ).coerceAtLeast(AudioConstants.OUTPUT_SAMPLE_RATE / 4 * 2)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()

        val format = AudioFormat.Builder()
            .setSampleRate(AudioConstants.OUTPUT_SAMPLE_RATE)
            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
            .build()

        return AudioTrack.Builder()
            .setAudioAttributes(attributes)
            .setAudioFormat(format)
            .setBufferSizeInBytes(minBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            .also {
                it.play()
                audioTrack = it
            }
    }

    /**
     * Writes raw 24kHz PCM16 mono bytes to the stream and returns normalized amplitude (0f..1f).
     */
    fun writeOutputPcm(bytes: ByteArray): Float {
        if (bytes.isEmpty()) return 0f
        val track = ensureOutputTrack()
        isPlayingAudio = true
        track.write(bytes, 0, bytes.size, AudioTrack.WRITE_BLOCKING)
        return computeNormalizedRms(bytes, bytes.size)
    }

    /**
     * Immediately stops and flushes queued assistant playback for smooth zero-latency barge-in.
     */
    fun interruptOutputImmediately() {
        isPlayingAudio = false
        val track = audioTrack ?: return
        try {
            track.pause()
            track.flush()
            track.play()
        } catch (e: Exception) {
            Log.w(TAG, "Error flushing AudioTrack: ${e.message}")
        }
    }

    /**
     * Plays a soft warm two-note crystalline chime when "Aaiyra" wakes up.
     */
    fun playWakeChime() {
        try {
            val sr = AudioConstants.OUTPUT_SAMPLE_RATE
            val noteDuration = (sr * 0.085).toInt()
            val totalSamples = noteDuration * 2
            val pcm = ByteArray(totalSamples * 2)
            val buffer = ByteBuffer.wrap(pcm).order(ByteOrder.LITTLE_ENDIAN)

            for (i in 0 until totalSamples) {
                val freq = if (i < noteDuration) 587.33 else 880.0 // D5 -> A5
                val localIdx = if (i < noteDuration) i else i - noteDuration
                val env = (1.0 - localIdx.toDouble() / noteDuration) *
                    (localIdx.toDouble() / (sr * 0.008)).coerceAtMost(1.0)
                val sample = (sin(2.0 * PI * freq * i / sr) * env * 0.18 * Short.MAX_VALUE)
                    .toInt()
                    .toShort()
                buffer.putShort(sample)
            }
            val track = ensureOutputTrack()
            track.write(pcm, 0, pcm.size, AudioTrack.WRITE_NON_BLOCKING)
        } catch (e: Exception) {
            Log.w(TAG, "Wake chime skipped: ${e.message}")
        }
    }

    fun releaseOutput() {
        isPlayingAudio = false
        try {
            audioTrack?.pause()
            audioTrack?.flush()
            audioTrack?.release()
        } catch (_: Exception) {
        }
        audioTrack = null
        releaseEffects()
    }

    companion object {
        fun computeNormalizedRms(buffer: ByteArray, byteCount: Int): Float {
            if (byteCount < 2) return 0f
            var sumSq = 0.0
            val samples = byteCount / 2
            var i = 0
            while (i + 1 < byteCount) {
                val lo = buffer[i].toInt() and 0xFF
                val hi = buffer[i + 1].toInt()
                val sample = (hi shl 8) or lo
                val norm = sample / 32768.0
                sumSq += norm * norm
                i += 2
            }
            val rms = sqrt(sumSq / samples).toFloat()
            // Gentle perceptual curve for smooth UI orb motion
            return (rms * 3.8f).coerceIn(0f, 1f)
        }

        fun computeZeroCrossingRate(buffer: ByteArray, byteCount: Int): Float {
            if (byteCount < 4) return 0f
            var crossings = 0
            var prev = 0
            var i = 0
            var first = true
            while (i + 1 < byteCount) {
                val lo = buffer[i].toInt() and 0xFF
                val hi = buffer[i + 1].toInt()
                val sample = (hi shl 8) or lo
                if (!first && ((prev >= 0 && sample < 0) || (prev < 0 && sample >= 0))) {
                    crossings++
                }
                prev = sample
                first = false
                i += 2
            }
            return crossings.toFloat() / (byteCount / 2f)
        }

        fun computePeakRatio(buffer: ByteArray, byteCount: Int): Float {
            if (byteCount < 2) return 0f
            var peak = 0
            var i = 0
            while (i + 1 < byteCount) {
                val lo = buffer[i].toInt() and 0xFF
                val hi = buffer[i + 1].toInt()
                val sample = abs((hi shl 8) or lo)
                if (sample > peak) peak = sample
                i += 2
            }
            return (peak / 32768f).coerceIn(0f, 1f)
        }
    }
}
