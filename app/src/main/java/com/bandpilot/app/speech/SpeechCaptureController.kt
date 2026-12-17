package com.bandpilot.app.speech

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class SpeechCaptureState(
    val isServiceAvailable: Boolean = false,
    val hasMicPermission: Boolean = false,
    val isListening: Boolean = false,
    val committedText: String = "",
    val partialText: String = "",
    val rmsNormalized: Float = 0f,
    val statusMessage: String? = null
) {
    val combinedTranscript: String
        get() = listOf(committedText.trim(), partialText.trim())
            .filter { it.isNotEmpty() }
            .joinToString(" ")
}

interface SpeechCaptureController {
    val state: StateFlow<SpeechCaptureState>
    fun refreshCapabilities()
    fun startListening()
    fun stopListening()
    fun setTranscriptText(text: String)
    fun clearTranscript()
    fun dismissStatusMessage() = Unit
    fun release()
}

class AndroidSpeechCaptureController(
    context: Context
) : SpeechCaptureController {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var keepListening = false
    private var isDestroyed = false

    private val _state = MutableStateFlow(
        SpeechCaptureState(
            isServiceAvailable = isRecognitionAvailableSafe(),
            hasMicPermission = hasAudioPermissionSafe()
        )
    )
    override val state: StateFlow<SpeechCaptureState> = _state.asStateFlow()

    override fun refreshCapabilities() {
        val available = isRecognitionAvailableSafe()
        val granted = hasAudioPermissionSafe()
        _state.update {
            it.copy(
                isServiceAvailable = available,
                hasMicPermission = granted,
                statusMessage = when {
                    !available -> "On-device speech service is unavailable here. You can type or edit your spoken response below."
                    !granted -> "Microphone permission is needed for live speech capture, or you can type below."
                    else -> null
                }
            )
        }
    }

    override fun startListening() {
        mainHandler.post {
            if (isDestroyed) return@post
            refreshCapabilities()
            val current = _state.value
            if (!current.isServiceAvailable || !current.hasMicPermission) {
                keepListening = false
                _state.update { it.copy(isListening = false, rmsNormalized = 0f) }
                return@post
            }
            keepListening = true
            startRecognizerInternal()
        }
    }

    override fun stopListening() {
        mainHandler.post {
            keepListening = false
            val partial = _state.value.partialText.trim()
            if (partial.isNotEmpty()) {
                _state.update {
                    val merged = listOf(it.committedText.trim(), partial)
                        .filter { seg -> seg.isNotEmpty() }
                        .joinToString(" ")
                    it.copy(
                        committedText = merged,
                        partialText = "",
                        isListening = false,
                        rmsNormalized = 0f
                    )
                }
            } else {
                _state.update { it.copy(isListening = false, rmsNormalized = 0f) }
            }
            runCatching { speechRecognizer?.stopListening() }
        }
    }

    override fun setTranscriptText(text: String) {
        _state.update {
            it.copy(
                committedText = text,
                partialText = ""
            )
        }
    }

    override fun clearTranscript() {
        _state.update {
            it.copy(
                committedText = "",
                partialText = "",
                rmsNormalized = 0f
            )
        }
    }

    override fun dismissStatusMessage() {
        _state.update { it.copy(statusMessage = null) }
    }

    override fun release() {
        mainHandler.post {
            isDestroyed = true
            keepListening = false
            runCatching { speechRecognizer?.destroy() }
            speechRecognizer = null
        }
    }

    private fun startRecognizerInternal() {
        if (isDestroyed || !keepListening) return
        val recognizer = ensureRecognizer() ?: return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toLanguageTag())
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        runCatching {
            recognizer.startListening(intent)
            _state.update { it.copy(isListening = true, statusMessage = null) }
        }.onFailure { err ->
            keepListening = false
            _state.update {
                it.copy(
                    isListening = false,
                    rmsNormalized = 0f,
                    statusMessage = "Speech capture couldn't start (${err.message ?: "error"}). You can type below."
                )
            }
        }
    }

    private fun ensureRecognizer(): SpeechRecognizer? {
        speechRecognizer?.let { return it }
        if (!isRecognitionAvailableSafe()) return null
        return SpeechRecognizer.createSpeechRecognizer(appContext).apply {
            setRecognitionListener(listener)
            speechRecognizer = this
        }
    }

    private fun scheduleRestart() {
        if (isDestroyed || !keepListening) return
        mainHandler.postDelayed({
            if (!isDestroyed && keepListening) {
                startRecognizerInternal()
            }
        }, 160L)
    }

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _state.update { it.copy(isListening = true, statusMessage = null) }
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0.05f, 1f)
            _state.update { it.copy(rmsNormalized = normalized) }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            _state.update { it.copy(rmsNormalized = 0f) }
        }

        override fun onError(error: Int) {
            val shouldRestart = keepListening && (
                error == SpeechRecognizer.ERROR_NO_MATCH ||
                    error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
                )
            if (shouldRestart) {
                scheduleRestart()
                return
            }

            keepListening = false
            val message = when (error) {
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    "Microphone permission is required for live voice capture."
                SpeechRecognizer.ERROR_AUDIO ->
                    "Audio input error. Check your device microphone."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Speech recognition network timeout. You can edit the transcript manually."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                    "Speech recognizer is busy. Tap Mic again."
                else ->
                    "Voice capture stopped (code $error). You can type or retry."
            }
            _state.update {
                val partial = it.partialText.trim()
                val merged = if (partial.isNotEmpty()) {
                    listOf(it.committedText.trim(), partial)
                        .filter { seg -> seg.isNotEmpty() }
                        .joinToString(" ")
                } else {
                    it.committedText
                }
                it.copy(
                    committedText = merged,
                    partialText = "",
                    isListening = false,
                    rmsNormalized = 0f,
                    statusMessage = message
                )
            }
        }

        override fun onResults(results: Bundle?) {
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            val segment = matches?.firstOrNull()?.trim().orEmpty()
            _state.update { current ->
                val merged = listOf(current.committedText.trim(), segment)
                    .filter { it.isNotEmpty() }
                    .joinToString(" ")
                current.copy(
                    committedText = merged,
                    partialText = "",
                    rmsNormalized = 0f,
                    isListening = keepListening
                )
            }
            if (keepListening) {
                scheduleRestart()
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            if (partial.isNotEmpty()) {
                _state.update { it.copy(partialText = partial) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }

    private fun isRecognitionAvailableSafe(): Boolean =
        runCatching { SpeechRecognizer.isRecognitionAvailable(appContext) }.getOrDefault(false)

    private fun hasAudioPermissionSafe(): Boolean =
        ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
}
