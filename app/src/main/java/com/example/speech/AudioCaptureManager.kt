package com.example.speech

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.sqrt

class AudioCaptureManager {

    companion object {
        const val SAMPLE_RATE = 16_000
        private const val MAX_DURATION_SECONDS = 12
        private const val MAX_SAMPLES = SAMPLE_RATE * MAX_DURATION_SECONDS
        private const val SILENCE_THRESHOLD = 0.015f
        private const val SILENCE_HANGOVER_MS = 1_500L
    }

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val bufferLock = Any()
    private val capturedSamples = ArrayList<Float>(SAMPLE_RATE * 4)
    private var audioRecord: AudioRecord? = null
    private var captureJob: Job? = null

    @SuppressLint("MissingPermission")
    fun startCapture(
        scope: CoroutineScope,
        silenceAutoStop: Boolean,
        onAutoSilenceDetected: () -> Unit,
        onError: (String) -> Unit
    ) {
        stopAndReleaseOnly()
        synchronized(bufferLock) {
            capturedSamples.clear()
        }

        val minBufBytes = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)

        val record = try {
            AudioRecord(
                MediaRecorder.AudioSource.VOICE_RECOGNITION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                minBufBytes * 2
            )
        } catch (t: Throwable) {
            onError("Microphone initialization failed: ${t.message}")
            return
        }

        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            onError("AudioRecord could not be initialized on this device.")
            return
        }

        audioRecord = record
        _isRecording.value = true

        captureJob = scope.launch(Dispatchers.IO) {
            val chunk = ShortArray(1600) // 100ms chunks at 16kHz
            var heardSpeech = false
            var silenceDurationMs = 0L

            try {
                record.startRecording()
                while (isActive && _isRecording.value) {
                    val read = record.read(chunk, 0, chunk.size)
                    if (read > 0) {
                        var sumSquares = 0.0
                        synchronized(bufferLock) {
                            for (i in 0 until read) {
                                if (capturedSamples.size >= MAX_SAMPLES) break
                                val sample = chunk[i] / 32768f
                                capturedSamples.add(sample)
                                sumSquares += (sample * sample)
                            }
                        }
                        val rms = sqrt(sumSquares / read).toFloat().coerceIn(0f, 1f)
                        _amplitude.value = (rms * 4.5f).coerceIn(0f, 1f)

                        if (rms > SILENCE_THRESHOLD) {
                            heardSpeech = true
                            silenceDurationMs = 0L
                        } else if (heardSpeech && silenceAutoStop) {
                            silenceDurationMs += (read * 1000L) / SAMPLE_RATE
                            if (silenceDurationMs >= SILENCE_HANGOVER_MS) {
                                _isRecording.value = false
                                onAutoSilenceDetected()
                                break
                            }
                        }

                        val atMax = synchronized(bufferLock) { capturedSamples.size >= MAX_SAMPLES }
                        if (atMax) {
                            _isRecording.value = false
                            onAutoSilenceDetected()
                            break
                        }
                    } else if (read < 0) {
                        break
                    }
                }
            } catch (t: Throwable) {
                onError("Audio capture interrupted: ${t.message}")
            } finally {
                releaseHardwareQuietly()
            }
        }
    }

    fun stopAndTakeAudio(): FloatArray {
        _isRecording.value = false
        captureJob?.cancel()
        captureJob = null
        releaseHardwareQuietly()
        _amplitude.value = 0f
        return synchronized(bufferLock) {
            val out = FloatArray(capturedSamples.size)
            for (i in capturedSamples.indices) {
                out[i] = capturedSamples[i]
            }
            capturedSamples.clear()
            out
        }
    }

    fun stopAndReleaseOnly() {
        _isRecording.value = false
        captureJob?.cancel()
        captureJob = null
        releaseHardwareQuietly()
        _amplitude.value = 0f
        synchronized(bufferLock) {
            capturedSamples.clear()
        }
    }

    private fun releaseHardwareQuietly() {
        val rec = audioRecord ?: return
        audioRecord = null
        try {
            if (rec.recordingState == AudioRecord.RECORDSTATE_RECORDING) {
                rec.stop()
            }
        } catch (_: Throwable) {
        }
        try {
            rec.release()
        } catch (_: Throwable) {
        }
    }
}
