package com.ritmada.keyboard

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.Manifest

class VoiceInput(
    private val context: Context,
    private val onResult: (String) -> Unit,
    private val onError: (String) -> Unit
) {

    private var recognizer: SpeechRecognizer? = null
    private var listening = false

    fun start(languageTag: String) {
        if (!hasPermission(context)) {
            onError("Microphone permission not granted. Enable it in Ritmada settings.")
            return
        }
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            onError("Voice input is not available on this device.")
            return
        }
        try {
            val speech = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
                recognizer = it
            }
            speech.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                }

                override fun onBeginningOfSpeech() {
                }

                override fun onRmsChanged(rmsdB: Float) {
                }

                override fun onBufferReceived(buffer: ByteArray?) {
                }

                override fun onEndOfSpeech() {
                }

                override fun onError(error: Int) {
                    listening = false
                    onError(errorMessage(error))
                }

                override fun onResults(results: Bundle?) {
                    listening = false
                    val text = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                    if (text.isNullOrEmpty()) {
                        onError("No speech recognized")
                    } else {
                        onResult(text)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                }

                override fun onEvent(eventType: Int, params: Bundle?) {
                }
            })
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            listening = true
            speech.startListening(intent)
        } catch (e: Exception) {
            listening = false
            onError("Unable to start voice input")
        }
    }

    fun stop() {
        if (!listening) return
        listening = false
        try {
            recognizer?.stopListening()
        } catch (e: Exception) {
            // Ignore stop errors.
        }
    }

    fun destroy() {
        listening = false
        try {
            recognizer?.destroy()
        } catch (e: Exception) {
            // Ignore destroy errors.
        }
        recognizer = null
    }

    private fun errorMessage(error: Int): String {
        return when (error) {
            SpeechRecognizer.ERROR_AUDIO -> "Audio recording error"
            SpeechRecognizer.ERROR_CLIENT -> "Voice input error"
            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                "Microphone permission not granted. Enable it in Ritmada settings."
            SpeechRecognizer.ERROR_NETWORK -> "Network error during voice input"
            SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Voice input timed out"
            SpeechRecognizer.ERROR_NO_MATCH -> "No speech recognized"
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Voice recognizer is busy"
            SpeechRecognizer.ERROR_SERVER -> "Voice server error"
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected"
            else -> "Voice input unavailable"
        }
    }

    companion object {
        fun hasPermission(context: Context): Boolean {
            return context.checkSelfPermission(Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        }
    }
}
