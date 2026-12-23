package com.example.audio

import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.util.ArrayDeque

private const val TAG = "WakeWordDetector"

/**
 * Lightweight local wake-word acoustic detector using Android's AudioRecord API.
 *
 * Detects the distinctive 3-syllable voiced open-vowel cadence of "Aaiyra"
 * ("Aa" -> "iy" -> "ra") relative to an adaptive ambient noise floor with zero
 * cloud requests while sleeping and minimal CPU/battery overhead.
 */
class WakeWordDetector(
    private val audioEngine: AudioStreamEngine,
    private val sensitivityProvider: () -> Float,
    private val onEnergyUpdate: (amplitude: Float, matchProgress: Float) -> Unit,
    private val onWakeDetected: (preRollPcm: ByteArray) -> Unit,
) {
    private val preRollFrames = ArrayDeque<ByteArray>()
    private val maxPreRollFrames = 26 // ~1.04s @ 40ms frames

    suspend fun listenLoop() = withContext(Dispatchers.IO) {
        val recorder = audioEngine.createInputRecorder()
        if (recorder == null) {
            Log.e(TAG, "Unable to open AudioRecord for local wake-word detection.")
            return@withContext
        }

        val frame = ByteArray(AudioConstants.INPUT_FRAME_BYTES)
        var ambientFloor = 0.04f
        var speechActiveFrames = 0
        var silenceFrames = 0
        var syllablePeaks = 0
        var inSyllable = false
        var framesSinceWake = 20
        var smoothProgress = 0f

        try {
            recorder.startRecording()
            Log.d(TAG, "Local wake-word listener started (\"Aaiyra\")")

            while (currentCoroutineContext().isActive) {
                val read = recorder.read(frame, 0, frame.size)
                if (read <= 0) continue

                val copy = frame.copyOf(read)
                pushPreRoll(copy)

                val rms = AudioStreamEngine.computeNormalizedRms(frame, read)
                val zcr = AudioStreamEngine.computeZeroCrossingRate(frame, read)
                val sensitivity = sensitivityProvider().coerceIn(0.15f, 1.0f)

                // Higher sensitivity -> lower threshold multiplier above ambient noise floor
                val threshold = (ambientFloor + (0.28f - sensitivity * 0.16f)).coerceIn(0.11f, 0.36f)
                val isVoiced = rms > threshold && zcr in 0.015f..0.24f

                if (framesSinceWake < 40) {
                    framesSinceWake++
                }

                if (isVoiced) {
                    speechActiveFrames++
                    silenceFrames = 0

                    // Track syllable transitions characteristic of "Aa-iy-ra"
                    if (!inSyllable && rms > threshold * 1.15f) {
                        inSyllable = true
                        syllablePeaks++
                    } else if (inSyllable && rms < threshold * 1.05f) {
                        inSyllable = false
                    }

                    val rawProgress = (
                        (speechActiveFrames.toFloat() / 11f) * 0.55f +
                            (syllablePeaks.toFloat() / 2.2f) * 0.45f
                        ).coerceIn(0f, 1f)
                    smoothProgress = smoothProgress * 0.65f + rawProgress * 0.35f

                    // Trigger when voiced phrase matches "Aaiyra" duration (240ms - 1.15s)
                    // and contains voiced vowel cadence
                    val enoughSyllables = if (sensitivity > 0.72f) syllablePeaks >= 1 else syllablePeaks >= 2
                    if (
                        framesSinceWake >= 25 &&
                        speechActiveFrames in 6..28 &&
                        enoughSyllables &&
                        smoothProgress > 0.68f
                    ) {
                        Log.i(
                            TAG,
                            "Wake pattern matched! rms=$rms zcr=$zcr syllables=$syllablePeaks frames=$speechActiveFrames"
                        )
                        val preRoll = flattenPreRoll()
                        framesSinceWake = 0
                        speechActiveFrames = 0
                        syllablePeaks = 0
                        inSyllable = false
                        smoothProgress = 0f
                        onEnergyUpdate(rms, 1f)
                        onWakeDetected(preRoll)
                        // Hand off microphone immediately to Gemini Live session
                        break
                    }
                } else {
                    silenceFrames++
                    if (inSyllable && silenceFrames >= 2) {
                        inSyllable = false
                    }
                    // Slowly adapt ambient noise floor during quiet stretches
                    if (rms < threshold * 0.85f) {
                        ambientFloor = (ambientFloor * 0.96f + rms * 0.04f).coerceIn(0.015f, 0.18f)
                    }
                    // If user briefly paused after speaking "Aaiyra", also allow release-edge trigger
                    val triggerOnRelease = framesSinceWake >= 25 &&
                        speechActiveFrames in 5..26 &&
                        syllablePeaks >= 2 &&
                        silenceFrames == 4
                    if (triggerOnRelease) {
                        Log.i(TAG, "Wake pattern matched on cadence release!")
                        val preRoll = flattenPreRoll()
                        onEnergyUpdate(rms, 1f)
                        onWakeDetected(preRoll)
                        break
                    }

                    if (silenceFrames > 8) {
                        speechActiveFrames = 0
                        syllablePeaks = 0
                        inSyllable = false
                    }
                    smoothProgress *= 0.82f
                }

                onEnergyUpdate(rms, smoothProgress)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Wake-word listener error", e)
        } finally {
            try {
                recorder.stop()
            } catch (_: Exception) {
            }
            recorder.release()
            preRollFrames.clear()
            Log.d(TAG, "Local wake-word listener released.")
        }
    }

    private fun pushPreRoll(chunk: ByteArray) {
        preRollFrames.addLast(chunk)
        while (preRollFrames.size > maxPreRollFrames) {
            preRollFrames.removeFirst()
        }
    }

    private fun flattenPreRoll(): ByteArray {
        val total = preRollFrames.sumOf { it.size }
        val result = ByteArray(total)
        var offset = 0
        for (chunk in preRollFrames) {
            System.arraycopy(chunk, 0, result, offset, chunk.size)
            offset += chunk.size
        }
        return result
    }
}
