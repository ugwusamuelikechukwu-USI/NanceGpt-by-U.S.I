package com.example.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

data class VoiceOption(
    val id: String,
    val label: String,
    val localeTag: String,
    val networkRequired: Boolean,
)

class NancyVoiceEngine(private val context: Context) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null
    private var voiceMap: Map<String, Voice> = emptyMap()
    private val pendingUtterances = AtomicInteger(0)
    private var onQueueFinishedCallback: (() -> Unit)? = null

    private val _speakingState = MutableStateFlow(false)
    val speakingState: StateFlow<Boolean> = _speakingState.asStateFlow()

    private val _listeningState = MutableStateFlow(false)
    val listeningState: StateFlow<Boolean> = _listeningState.asStateFlow()

    private val _audioLevel = MutableStateFlow(0f)
    val audioLevel: StateFlow<Float> = _audioLevel.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    private val _selectedVoiceId = MutableStateFlow<String?>(null)
    val selectedVoiceId: StateFlow<String?> = _selectedVoiceId.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                tts?.language = Locale.US
                loadAvailableVoices()
                selectNaturalFemaleVoice()
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _speakingState.value = true
                        _audioLevel.value = 0.58f
                    }

                    override fun onDone(utteranceId: String?) {
                        handleUtteranceComplete()
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        handleUtteranceComplete()
                    }

                    override fun onRangeStart(utteranceId: String?, start: Int, end: Int, frame: Int) {
                        val energy = 0.38f + ((start * 3 + end) % 7) * 0.085f
                        _audioLevel.value = energy.coerceIn(0.3f, 0.98f)
                    }
                })
            } else {
                _voiceError.value = "On-device speech synthesis unavailable on this device."
            }
        }
    }

    private fun handleUtteranceComplete() {
        val remaining = pendingUtterances.decrementAndGet().coerceAtLeast(0)
        pendingUtterances.set(remaining)
        if (remaining == 0) {
            _speakingState.value = false
            _audioLevel.value = 0f
            val callback = onQueueFinishedCallback
            if (callback != null) {
                mainHandler.post { callback() }
            }
        }
    }

    private fun loadAvailableVoices() {
        val voices = tts?.voices.orEmpty()
            .filter { it.locale.language.equals("en", ignoreCase = true) }
            .sortedWith(
                compareByDescending<Voice> { it.locale.country == "US" }
                    .thenBy { it.isNetworkConnectionRequired }
                    .thenBy { it.name },
            )
            .take(16)
        voiceMap = voices.associateBy { it.name }
        _availableVoices.value = voices.mapIndexed { idx, voice ->
            val shortLocale = voice.locale.toLanguageTag()
            val qualifier = if (voice.isNetworkConnectionRequired) "HQ Net" else "On-Device"
            VoiceOption(
                id = voice.name,
                label = "Voice ${idx + 1} · $shortLocale ($qualifier)",
                localeTag = shortLocale,
                networkRequired = voice.isNetworkConnectionRequired,
            )
        }
    }

    private fun selectNaturalFemaleVoice() {
        val voices = tts?.voices ?: return
        val preferred = voices.firstOrNull { voice ->
            voice.locale.language == Locale.US.language &&
                (voice.name.contains("female", ignoreCase = true) ||
                    voice.name.contains("sfg", ignoreCase = true) ||
                    voice.name.contains("tpf", ignoreCase = true) ||
                    voice.name.contains("iom", ignoreCase = true) ||
                    voice.name.contains("sfb", ignoreCase = true))
        } ?: voices.firstOrNull { it.locale.language == Locale.ENGLISH.language }
        if (preferred != null) {
            tts?.voice = preferred
            _selectedVoiceId.value = preferred.name
        }
    }

    fun selectVoice(voiceId: String?) {
        if (voiceId.isNullOrBlank()) return
        val match = voiceMap[voiceId]
        if (match != null) {
            tts?.voice = match
            _selectedVoiceId.value = match.name
        }
    }

    fun setOnSpeechQueueFinished(callback: (() -> Unit)?) {
        onQueueFinishedCallback = callback
    }

    private fun sanitizeForSpeech(text: String): String =
        text
            .replace(Regex("```[\\s\\S]*?```"), " code block omitted. ")
            .replace(Regex("[*#`_~>]+"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(3600)

    fun speak(text: String, rate: Float = 1.0f, pitch: Float = 1.0f) {
        enqueueSpeech(text = text, rate = rate, pitch = pitch, flushQueue = true)
    }

    fun speakQueued(text: String, rate: Float = 1.0f, pitch: Float = 1.0f) {
        enqueueSpeech(text = text, rate = rate, pitch = pitch, flushQueue = false)
    }

    private fun enqueueSpeech(text: String, rate: Float, pitch: Float, flushQueue: Boolean) {
        if (!ttsReady) {
            _voiceError.value = "Voice engine is still initializing."
            return
        }
        val clean = sanitizeForSpeech(text)
        if (clean.isBlank()) return
        _voiceError.value = null
        mainHandler.post {
            tts?.setSpeechRate(rate.coerceIn(0.6f, 1.8f))
            tts?.setPitch(pitch.coerceIn(0.6f, 1.6f))
            if (flushQueue) {
                pendingUtterances.set(0)
            }
            pendingUtterances.incrementAndGet()
            _speakingState.value = true
            val mode = if (flushQueue) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val result = tts?.speak(clean, mode, null, UUID.randomUUID().toString())
            if (result != TextToSpeech.SUCCESS) {
                pendingUtterances.decrementAndGet().coerceAtLeast(0).let { pendingUtterances.set(it) }
                if (pendingUtterances.get() == 0) _speakingState.value = false
            }
        }
    }

    fun stopSpeaking() {
        pendingUtterances.set(0)
        mainHandler.post {
            tts?.stop()
        }
        _speakingState.value = false
        _audioLevel.value = 0f
    }

    fun startListening(
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onNoSpeech: (() -> Unit)? = null,
    ) {
        mainHandler.post {
            stopSpeaking()
            if (!SpeechRecognizer.isRecognitionAvailable(context)) {
                _voiceError.value = "Speech recognition is not available on this device."
                return@post
            }
            _voiceError.value = null
            if (speechRecognizer == null) {
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context.applicationContext)
            }
            speechRecognizer?.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _listeningState.value = true
                }

                override fun onBeginningOfSpeech() {
                    _listeningState.value = true
                }

                override fun onRmsChanged(rmsdB: Float) {
                    _audioLevel.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                }

                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    _listeningState.value = false
                    _audioLevel.value = 0f
                }

                override fun onError(error: Int) {
                    _listeningState.value = false
                    _audioLevel.value = 0f
                    if (error == SpeechRecognizer.ERROR_NO_MATCH || error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT) {
                        if (onNoSpeech != null) {
                            onNoSpeech()
                            return
                        }
                    }
                    _voiceError.value = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                        SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — tap mic to try again."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Recognizer busy — retrying shortly."
                        else -> "Voice capture stopped (code $error)."
                    }
                }

                override fun onResults(results: Bundle?) {
                    _listeningState.value = false
                    _audioLevel.value = 0f
                    val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (spoken.isNotBlank()) {
                        onFinal(spoken)
                    } else {
                        onNoSpeech?.invoke()
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull().orEmpty()
                    if (partial.isNotBlank()) onPartial(partial)
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1100L)
            }
            try {
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                _listeningState.value = false
                _voiceError.value = e.localizedMessage ?: "Unable to start microphone."
            }
        }
    }

    fun stopListening() {
        mainHandler.post {
            try {
                speechRecognizer?.cancel()
            } catch (_: Exception) {
            }
        }
        _listeningState.value = false
        _audioLevel.value = 0f
    }

    fun clearError() {
        _voiceError.value = null
    }

    fun release() {
        onQueueFinishedCallback = null
        stopListening()
        stopSpeaking()
        mainHandler.post {
            tts?.shutdown()
            tts = null
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
    }
}
