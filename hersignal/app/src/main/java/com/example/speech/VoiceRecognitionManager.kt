package com.example.speech

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

/**
 * Manages native Android SpeechRecognizer lifecycle, live audio amplitude (RMS dB),
 * partial streaming transcription, and delivers final recognized text for zero-friction
 * symptom logging.
 */
class VoiceRecognitionManager(private val context: Context) {

    private val tag = "VoiceRecognitionMgr"
    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null

    // Callback invoked when final speech is captured
    var onSpeechFinalResultListener: ((String) -> Unit)? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _transcription = MutableStateFlow("")
    val transcription: StateFlow<String> = _transcription.asStateFlow()

    private val _rmsDb = MutableStateFlow(0f)
    val rmsDb: StateFlow<Float> = _rmsDb.asStateFlow()

    private val _isProcessing = MutableStateFlow(false)
    val isProcessing: StateFlow<Boolean> = _isProcessing.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    fun isAvailable(): Boolean {
        return SpeechRecognizer.isRecognitionAvailable(context)
    }

    /**
     * Starts listening for voice input on the Android MainLooper.
     */
    fun startListening() {
        mainHandler.post {
            _errorMessage.value = null
            _transcription.value = ""
            _isProcessing.value = false

            if (!isAvailable()) {
                Log.w(tag, "SpeechRecognizer not natively available on this environment; enabling simulation fallback")
                _isListening.value = true
                return@post
            }

            try {
                destroyRecognizer()
                val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
                speechRecognizer = recognizer

                recognizer.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        Log.d(tag, "onReadyForSpeech")
                        _isListening.value = true
                        _isProcessing.value = false
                    }

                    override fun onBeginningOfSpeech() {
                        Log.d(tag, "onBeginningOfSpeech")
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                        // Normalize raw rmsdB (typically -2..10) to 0f..1f for UI ripples
                        val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                        _rmsDb.value = normalized
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {}

                    override fun onEndOfSpeech() {
                        Log.d(tag, "onEndOfSpeech")
                        _isListening.value = false
                        _isProcessing.value = true
                    }

                    override fun onError(error: Int) {
                        _isListening.value = false
                        _isProcessing.value = false
                        val errorDesc = getErrorDescription(error)
                        Log.w(tag, "SpeechRecognizer error: $error ($errorDesc)")

                        // If user already spoke partial text and error is NO_MATCH or TIMEOUT,
                        // deliver the captured partial text for zero-friction save
                        val currentText = _transcription.value.trim()
                        if (currentText.length > 3) {
                            onSpeechFinalResultListener?.invoke(currentText)
                        } else if (error != SpeechRecognizer.ERROR_NO_MATCH && error != SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                            _errorMessage.value = errorDesc
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        Log.d(tag, "onResults")
                        _isListening.value = false
                        _isProcessing.value = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val finalResult = matches?.firstOrNull()?.trim() ?: _transcription.value.trim()

                        if (finalResult.isNotBlank()) {
                            _transcription.value = finalResult
                            Log.i(tag, "Delivering final transcript (chars=${finalResult.length})")
                            onSpeechFinalResultListener?.invoke(finalResult)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {
                        val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val partial = matches?.firstOrNull()
                        if (!partial.isNullOrBlank()) {
                            _transcription.value = partial
                        }
                    }

                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toString())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                    // Generous silence lengths for natural patient pauses
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 2000L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
                    putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1000L)
                    putExtra("android.speech.extra.PREFER_OFFLINE", true)
                }

                recognizer.startListening(intent)
            } catch (e: Exception) {
                Log.e(tag, "Failed to start speech recognition", e)
                _isListening.value = false
                _isProcessing.value = false
                _errorMessage.value = e.localizedMessage ?: "Speech recognition initialization error"
            }
        }
    }

    /**
     * Stops listening and requests final recognition results from the audio buffer.
     */
    fun stopListening() {
        mainHandler.post {
            try {
                if (_isListening.value) {
                    _isListening.value = false
                    _isProcessing.value = true
                    speechRecognizer?.stopListening()
                    // If recognizer isn't available or had partial text, trigger result
                    val currentText = _transcription.value.trim()
                    if (currentText.isNotBlank()) {
                        onSpeechFinalResultListener?.invoke(currentText)
                        _isProcessing.value = false
                    }
                }
            } catch (e: Exception) {
                Log.e(tag, "Error stopping SpeechRecognizer", e)
                _isListening.value = false
                _isProcessing.value = false
            }
        }
    }

    /**
     * Cancels active voice capture without emitting a final result.
     */
    fun cancelListening() {
        mainHandler.post {
            try {
                speechRecognizer?.cancel()
                destroyRecognizer()
            } catch (_: Exception) {}
            _isListening.value = false
            _isProcessing.value = false
            _rmsDb.value = 0f
            _transcription.value = ""
            _errorMessage.value = null
        }
    }

    /**
     * Injects simulated speech transcript, used for testing or emulator environments
     * where real audio hardware is not linked to voice input.
     */
    fun setSimulatedSpeech(text: String, triggerListener: Boolean = true) {
        _transcription.value = text
        _isListening.value = false
        _isProcessing.value = false
        if (triggerListener) {
            onSpeechFinalResultListener?.invoke(text)
        }
    }

    fun clearTranscription() {
        _transcription.value = ""
        _errorMessage.value = null
        _isProcessing.value = false
    }

    private fun destroyRecognizer() {
        try {
            speechRecognizer?.destroy()
        } catch (_: Exception) {}
        speechRecognizer = null
    }

    fun destroy() {
        mainHandler.post {
            destroyRecognizer()
            onSpeechFinalResultListener = null
        }
    }

    private fun getErrorDescription(error: Int): String {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error. Check microphone."
            SpeechRecognizer.ERROR_CLIENT -> "Speech recognition client error."
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
            SpeechRecognizer.ERROR_NETWORK -> "Network issue while accessing speech service."
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Speech service network timeout."
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized. Speak clearly into the microphone."
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech service is busy. Please try again."
            SpeechRecognizer.ERROR_SERVER -> "Recognition server error."
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected in timeframe."
            else -> "Speech recognition error code: $error"
        }
    }
}
