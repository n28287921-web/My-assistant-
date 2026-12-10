package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import android.util.Log
import com.example.data.model.JarvisLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "JarvisVoiceManager"

enum class VoiceListeningMode {
    IDLE,
    WAKE_WORD_WATCH,
    ACTIVE_COMMAND
}

class JarvisVoiceManager(context: Context) {
    private val appContext = context.applicationContext

    private var tts: TextToSpeech? = null
    private var ttsReady = false

    private var speechRecognizer: SpeechRecognizer? = null

    private val _listeningMode = MutableStateFlow(VoiceListeningMode.IDLE)
    val listeningMode: StateFlow<VoiceListeningMode> = _listeningMode.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _voiceStatus = MutableStateFlow("Voice Ready")
    val voiceStatus: StateFlow<String> = _voiceStatus.asStateFlow()

    private var onCommandRecognized: ((String) -> Unit)? = null
    private var onVoiceError: ((String) -> Unit)? = null
    private var activeLanguage: JarvisLanguage = JarvisLanguage.BILINGUAL
    private var femaleVoiceEnabled: Boolean = true

    init {
        tts = TextToSpeech(appContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                configureTtsVoice(activeLanguage, femaleVoiceEnabled)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
            } else {
                Log.w(TAG, "TextToSpeech initialization failed with status=$status")
            }
        }
    }

    fun updateVoiceConfig(language: JarvisLanguage, femaleEnabled: Boolean) {
        activeLanguage = language
        femaleVoiceEnabled = femaleEnabled
        if (ttsReady) {
            configureTtsVoice(language, femaleEnabled)
        }
    }

    private fun configureTtsVoice(language: JarvisLanguage, femaleEnabled: Boolean) {
        val engine = tts ?: return
        val locale = when (language) {
            JarvisLanguage.HI -> Locale("hi", "IN")
            JarvisLanguage.EN -> Locale("en", "IN")
            JarvisLanguage.BILINGUAL -> Locale("hi", "IN")
        }
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }

        val voices = try {
            engine.voices.orEmpty()
        } catch (_: Exception) {
            emptySet()
        }

        if (voices.isNotEmpty() && femaleEnabled) {
            val femaleCandidate = selectPreferredFemaleVoice(voices, locale)
            if (femaleCandidate != null) {
                engine.voice = femaleCandidate
            }
            engine.setPitch(1.08f)
            engine.setSpeechRate(1.0f)
        } else {
            engine.setPitch(1.0f)
            engine.setSpeechRate(1.0f)
        }
    }

    private fun selectPreferredFemaleVoice(voices: Set<Voice>, targetLocale: Locale): Voice? {
        val matchingLangVoices = voices.filter {
            it.locale.language.equals(targetLocale.language, ignoreCase = true)
        }
        val pool = matchingLangVoices.ifEmpty { voices.toList() }
        // Heuristic for Android / Samsung / Google TTS female voice IDs (e.g. hi-in-x-hia, hif, female, network)
        return pool.firstOrNull { voice ->
            val name = voice.name.lowercase()
            name.contains("female") ||
                name.contains("hia") ||
                name.contains("hid") ||
                name.contains("hif") ||
                name.contains("enia") ||
                name.contains("end") ||
                name.contains("-f-") ||
                voice.features.orEmpty().any { it.contains("female", ignoreCase = true) }
        } ?: pool.firstOrNull()
    }

    fun speak(text: String, language: JarvisLanguage) {
        val engine = tts ?: return
        if (!ttsReady || text.isBlank()) return
        val effectiveLang = when {
            text.any { it in '\u0900'..'\u097F' } -> JarvisLanguage.HI
            language == JarvisLanguage.HI -> JarvisLanguage.HI
            else -> JarvisLanguage.EN
        }
        configureTtsVoice(effectiveLang, femaleVoiceEnabled)
        engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_utterance_${System.currentTimeMillis()}")
    }

    fun stopSpeaking() {
        tts?.stop()
        _isSpeaking.value = false
    }

    fun isSpeechRecognitionAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startCommandListening(
        language: JarvisLanguage,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        startRecognitionInternal(
            mode = VoiceListeningMode.ACTIVE_COMMAND,
            language = language,
            onResult = onResult,
            onError = onError
        )
    }

    fun startWakeWordWatch(
        language: JarvisLanguage,
        onWakeCommand: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        startRecognitionInternal(
            mode = VoiceListeningMode.WAKE_WORD_WATCH,
            language = language,
            onResult = onWakeCommand,
            onError = onError
        )
    }

    private fun startRecognitionInternal(
        mode: VoiceListeningMode,
        language: JarvisLanguage,
        onResult: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
            onError("Speech recognition service is not available on this device.")
            return
        }

        stopListening()
        onCommandRecognized = onResult
        onVoiceError = onError
        activeLanguage = language
        _listeningMode.value = mode
        _partialTranscript.value = ""
        _voiceStatus.value = if (mode == VoiceListeningMode.WAKE_WORD_WATCH) {
            "Listening for \"Hey JARVIS\"..."
        } else {
            "Listening (${language.label})..."
        }

        val recognizer = SpeechRecognizer.createSpeechRecognizer(appContext)
        speechRecognizer = recognizer

        recognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _voiceStatus.value = if (mode == VoiceListeningMode.WAKE_WORD_WATCH) {
                    "Say \"Hey JARVIS\" + command"
                } else {
                    "Speak now in Hindi or English..."
                }
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}

            override fun onError(error: Int) {
                val msg = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic to try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Network unavailable for speech recognition."
                    else -> "Voice recognition error ($error)."
                }
                if (mode == VoiceListeningMode.WAKE_WORD_WATCH &&
                    (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT)
                ) {
                    // Restart wake-word watch gently
                    restartWakeWordWatch(language)
                } else {
                    _listeningMode.value = VoiceListeningMode.IDLE
                    _voiceStatus.value = msg
                    onVoiceError?.invoke(msg)
                }
            }

            override fun onResults(results: Bundle?) {
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                val transcript = matches.firstOrNull().orEmpty().trim()
                _partialTranscript.value = transcript

                if (transcript.isBlank()) {
                    _listeningMode.value = VoiceListeningMode.IDLE
                    _voiceStatus.value = "Voice Ready"
                    return
                }

                if (mode == VoiceListeningMode.WAKE_WORD_WATCH) {
                    val lower = transcript.lowercase()
                    val wakeTriggers = listOf("hey jarvis", "jarvis", "हे जार्विस", "जार्विस")
                    val matchedTrigger = wakeTriggers.firstOrNull { lower.contains(it) }
                    if (matchedTrigger != null) {
                        val stripped = lower.substringAfter(matchedTrigger).trim().ifBlank {
                            "Hello Jarvis"
                        }
                        _listeningMode.value = VoiceListeningMode.IDLE
                        _voiceStatus.value = "Wake word detected!"
                        onCommandRecognized?.invoke(stripped)
                    } else {
                        _voiceStatus.value = "Waiting for \"Hey JARVIS\"..."
                        restartWakeWordWatch(language)
                    }
                } else {
                    _listeningMode.value = VoiceListeningMode.IDLE
                    _voiceStatus.value = "Voice Ready"
                    onCommandRecognized?.invoke(transcript)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    _partialTranscript.value = partial
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language.bcp47)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
        }
        recognizer.startListening(intent)
    }

    private fun restartWakeWordWatch(language: JarvisLanguage) {
        val cmdCb = onCommandRecognized ?: return
        val errCb = onVoiceError ?: return
        if (_listeningMode.value == VoiceListeningMode.WAKE_WORD_WATCH) {
            startRecognitionInternal(VoiceListeningMode.WAKE_WORD_WATCH, language, cmdCb, errCb)
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
            _listeningMode.value = VoiceListeningMode.IDLE
            _voiceStatus.value = "Voice Ready"
        }
    }

    fun release() {
        stopListening()
        stopSpeaking()
        tts?.shutdown()
        tts = null
        ttsReady = false
    }
}
