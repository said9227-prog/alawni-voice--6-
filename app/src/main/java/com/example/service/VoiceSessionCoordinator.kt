package com.example.service

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.command.CommandEngine
import com.example.command.CommandExecutionResult
import com.example.data.local.SettingsRepository
import com.example.speech.AudioCaptureManager
import com.example.speech.MoonshineEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

enum class VoiceAssistantState {
    IDLE,
    LISTENING,
    PROCESSING,
    EXECUTING,
    SUCCESS,
    ERROR
}

data class VoiceUiSnapshot(
    val state: VoiceAssistantState = VoiceAssistantState.IDLE,
    val statusDetail: String = "Tap mic to speak an English command",
    val lastRecognizedText: String = "",
    val lastCommandJson: String = "",
    val lastExecutionMessage: String = "",
    val lastSuccess: Boolean? = null
)

class VoiceSessionCoordinator(
    private val context: Context,
    private val audioCaptureManager: AudioCaptureManager,
    private val moonshineEngine: MoonshineEngine,
    private val commandEngine: CommandEngine,
    private val settingsRepository: SettingsRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _uiSnapshot = MutableStateFlow(VoiceUiSnapshot())
    val uiSnapshot: StateFlow<VoiceUiSnapshot> = _uiSnapshot.asStateFlow()

    val amplitude: StateFlow<Float> = audioCaptureManager.amplitude

    private var resetJob: Job? = null

    fun onVoiceTriggerTapped() {
        when (_uiSnapshot.value.state) {
            VoiceAssistantState.IDLE,
            VoiceAssistantState.SUCCESS,
            VoiceAssistantState.ERROR -> startListening()
            VoiceAssistantState.LISTENING -> stopAndProcess()
            VoiceAssistantState.PROCESSING,
            VoiceAssistantState.EXECUTING -> {
                // Ignore rapid taps while model inference or action execution is running
            }
        }
    }

    fun startListening() {
        resetJob?.cancel()
        val hasMic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!hasMic) {
            setErrorState("Microphone permission required. Grant RECORD_AUDIO in Permissions.")
            return
        }

        if (!moonshineEngine.modelStatus.value.let {
                it == com.example.speech.ModelInstallStatus.READY_LOADED ||
                    it == com.example.speech.ModelInstallStatus.READY_UNLOADED
            }
        ) {
            moonshineEngine.refreshInstallState()
            if (moonshineEngine.modelStatus.value == com.example.speech.ModelInstallStatus.NOT_INSTALLED) {
                setErrorState("Model not installed. Download Moonshine Tiny in AI Model Manager.")
                return
            }
        }

        _uiSnapshot.value = _uiSnapshot.value.copy(
            state = VoiceAssistantState.LISTENING,
            statusDetail = "Listening... Tap again to stop"
        )

        scope.launch {
            val settings = settingsRepository.settingsFlow.first()
            moonshineEngine.updateRuntimeConfig(settings.cpuThreads, settings.autoUnloadSeconds)
            audioCaptureManager.startCapture(
                scope = scope,
                silenceAutoStop = settings.silenceAutoStop,
                onAutoSilenceDetected = {
                    scope.launch {
                        if (_uiSnapshot.value.state == VoiceAssistantState.LISTENING) {
                            stopAndProcess()
                        }
                    }
                },
                onError = { err ->
                    scope.launch { setErrorState(err) }
                }
            )
        }
    }

    fun stopAndProcess() {
        if (_uiSnapshot.value.state != VoiceAssistantState.LISTENING) return
        val samples = audioCaptureManager.stopAndTakeAudio()
        if (samples.size < AudioCaptureManager.SAMPLE_RATE / 4) {
            setErrorState("Recording too short. Speak clearly after tapping.")
            return
        }

        _uiSnapshot.value = _uiSnapshot.value.copy(
            state = VoiceAssistantState.PROCESSING,
            statusDetail = "Transcribing offline with Moonshine Tiny..."
        )

        scope.launch {
            val transcription = moonshineEngine.transcribeOffline(samples)
            transcription.fold(
                onSuccess = { res ->
                    if (res.text.isBlank()) {
                        setErrorState("Could not recognize speech. Please try again.")
                        return@launch
                    }
                    _uiSnapshot.value = _uiSnapshot.value.copy(
                        state = VoiceAssistantState.EXECUTING,
                        statusDetail = "Executing: \"${res.text}\"",
                        lastRecognizedText = res.text
                    )
                    val execResult: CommandExecutionResult = commandEngine.processTranscript(
                        recognizedText = res.text,
                        confidence = res.confidence,
                        recognitionTimeMs = res.recognitionTimeMs
                    )
                    if (execResult.success) {
                        setSuccessState(
                            recognizedText = res.text,
                            json = execResult.parsedCommand?.jsonPayload ?: "{}",
                            message = execResult.message
                        )
                    } else {
                        setErrorState(
                            message = execResult.message,
                            recognizedText = res.text,
                            json = execResult.parsedCommand?.jsonPayload ?: "{}"
                        )
                    }
                },
                onFailure = { err ->
                    setErrorState(err.message ?: "Transcription failed.")
                }
            )
        }
    }

    fun cancelListening() {
        audioCaptureManager.stopAndReleaseOnly()
        _uiSnapshot.value = _uiSnapshot.value.copy(
            state = VoiceAssistantState.IDLE,
            statusDetail = "Cancelled. Tap mic to speak."
        )
    }

    fun simulateTypedCommand(text: String) {
        scope.launch {
            _uiSnapshot.value = _uiSnapshot.value.copy(
                state = VoiceAssistantState.EXECUTING,
                statusDetail = "Parsing command...",
                lastRecognizedText = text
            )
            val result = commandEngine.processTranscript(
                recognizedText = text,
                confidence = 1.0f,
                recognitionTimeMs = 1L
            )
            if (result.success) {
                setSuccessState(
                    recognizedText = text,
                    json = result.parsedCommand?.jsonPayload ?: "{}",
                    message = result.message
                )
            } else {
                setErrorState(
                    message = result.message,
                    recognizedText = text,
                    json = result.parsedCommand?.jsonPayload ?: "{}"
                )
            }
        }
    }

    private fun setSuccessState(recognizedText: String, json: String, message: String) {
        _uiSnapshot.value = VoiceUiSnapshot(
            state = VoiceAssistantState.SUCCESS,
            statusDetail = message,
            lastRecognizedText = recognizedText,
            lastCommandJson = json,
            lastExecutionMessage = message,
            lastSuccess = true
        )
        scheduleReturnToIdle()
    }

    private fun setErrorState(
        message: String,
        recognizedText: String = _uiSnapshot.value.lastRecognizedText,
        json: String = _uiSnapshot.value.lastCommandJson
    ) {
        _uiSnapshot.value = VoiceUiSnapshot(
            state = VoiceAssistantState.ERROR,
            statusDetail = message,
            lastRecognizedText = recognizedText,
            lastCommandJson = json,
            lastExecutionMessage = message,
            lastSuccess = false
        )
        scheduleReturnToIdle()
    }

    private fun scheduleReturnToIdle() {
        resetJob?.cancel()
        resetJob = scope.launch {
            delay(2_400L)
            _uiSnapshot.value = _uiSnapshot.value.copy(
                state = VoiceAssistantState.IDLE,
                statusDetail = "Tap mic to speak an English command"
            )
        }
    }
}
