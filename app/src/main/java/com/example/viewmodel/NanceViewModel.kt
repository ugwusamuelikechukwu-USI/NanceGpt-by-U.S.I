package com.example.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.NancyAiRouter
import com.example.ai.NancyVoiceEngine
import com.example.ai.ProviderHealth
import com.example.ai.VoiceOption
import com.example.data.AuditLog
import com.example.data.AutomationTask
import com.example.data.ChatMessage
import com.example.data.ClassroomLesson
import com.example.data.ConnectedDevice
import com.example.data.Conversation
import com.example.data.CreativeJob
import com.example.data.LocalPreferences
import com.example.data.MemoryEntry
import com.example.data.NanceRepository
import com.example.data.UserProfile
import com.google.firebase.ai.type.content
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "NanceViewModel"
private const val STOP_TIMEOUT_MS = 5000L

sealed interface StreamState<out T> {
    data object Loading : StreamState<Nothing>
    data class Ready<T>(val data: T) : StreamState<T>
    data class Error(val message: String) : StreamState<Nothing>
}

data class PendingToolAction(
    val toolName: String,
    val summary: String,
    val rawRequest: String,
)

data class StudioImageState(
    val loading: Boolean = false,
    val bitmap: Bitmap? = null,
    val error: String? = null,
)

enum class VoiceTurnPhase {
    IDLE,
    LISTENING,
    THINKING,
    SPEAKING,
    PAUSED,
    ERROR,
}

class NanceViewModel(
    private val repository: NanceRepository,
    private val aiRouter: NancyAiRouter,
    private val voiceEngine: NancyVoiceEngine,
    private val localPrefs: LocalPreferences,
    val currentUserId: String,
    private val displayName: String,
    val userEmail: String?,
    private val photoUrl: String?,
) : ViewModel() {

    val isAuthorizedAdmin: Boolean = userEmail.equals("justthecoldguy@gmail.com", ignoreCase = true)

    private fun <T> Flow<T>.toStreamState(fallbackLabel: String): StateFlow<StreamState<T>> =
        this.map<T, StreamState<T>> { StreamState.Ready(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Stream error ($fallbackLabel)", root)
                emit(StreamState.Error(root.message ?: "Unable to load $fallbackLabel"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), StreamState.Loading)

    val profileState: StateFlow<StreamState<UserProfile?>> =
        repository.observeProfile(currentUserId).toStreamState("profile")

    val conversationsState: StateFlow<StreamState<List<Conversation>>> =
        repository.observeConversations(currentUserId).toStreamState("conversations")

    val memoriesState: StateFlow<StreamState<List<MemoryEntry>>> =
        repository.observeMemories(currentUserId).toStreamState("memories")

    val tasksState: StateFlow<StreamState<List<AutomationTask>>> =
        repository.observeTasks(currentUserId).toStreamState("tasks")

    val lessonsState: StateFlow<StreamState<List<ClassroomLesson>>> =
        repository.observeLessons(currentUserId).toStreamState("lessons")

    val creativeJobsState: StateFlow<StreamState<List<CreativeJob>>> =
        repository.observeCreativeJobs(currentUserId).toStreamState("creative jobs")

    val devicesState: StateFlow<StreamState<List<ConnectedDevice>>> =
        repository.observeDevices(currentUserId).toStreamState("devices")

    val auditLogsState: StateFlow<StreamState<List<AuditLog>>> =
        repository.observeAuditLogs(currentUserId).toStreamState("audit logs")

    val providerHealth: StateFlow<List<ProviderHealth>> = aiRouter.healthState
    val isSpeaking: StateFlow<Boolean> = voiceEngine.speakingState
    val isListening: StateFlow<Boolean> = voiceEngine.listeningState
    val audioLevel: StateFlow<Float> = voiceEngine.audioLevel
    val voiceError: StateFlow<String?> = voiceEngine.voiceError
    val availableVoices: StateFlow<List<VoiceOption>> = voiceEngine.availableVoices
    val selectedVoiceId: StateFlow<String?> = voiceEngine.selectedVoiceId

    private val _voicePhase = MutableStateFlow(VoiceTurnPhase.IDLE)
    val voicePhase: StateFlow<VoiceTurnPhase> = _voicePhase.asStateFlow()

    private val _liveVoiceActive = MutableStateFlow(false)
    val liveVoiceActive: StateFlow<Boolean> = _liveVoiceActive.asStateFlow()

    private val _handsFreeEnabled = MutableStateFlow(true)
    val handsFreeEnabled: StateFlow<Boolean> = _handsFreeEnabled.asStateFlow()

    private val _isMicMuted = MutableStateFlow(false)
    val isMicMuted: StateFlow<Boolean> = _isMicMuted.asStateFlow()

    private val _liveUserTranscript = MutableStateFlow("")
    val liveUserTranscript: StateFlow<String> = _liveUserTranscript.asStateFlow()

    private val _liveNancyCaption = MutableStateFlow("")
    val liveNancyCaption: StateFlow<String> = _liveNancyCaption.asStateFlow()

    private var voiceJob: Job? = null
    private var voiceFollowupJob: Job? = null
    private var isVoiceStreamActive = false
    private var spokenCharCursor = 0

    val autoSpeak: StateFlow<Boolean> = localPrefs.autoSpeak
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)
    val captionsEnabled: StateFlow<Boolean> = localPrefs.captionsEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)
    val privateAvatarUri: StateFlow<String?> = localPrefs.privateAvatarUri
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val activeMessagesState: StateFlow<StreamState<List<ChatMessage>>> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId.isNullOrBlank()) flowOf(emptyList())
                else repository.observeMessages(currentUserId, convId)
            }
            .toStreamState("messages")

    private val _streamingReply = MutableStateFlow<String?>(null)
    val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _chatError = MutableStateFlow<String?>(null)
    val chatError: StateFlow<String?> = _chatError.asStateFlow()

    private val _snackbar = MutableStateFlow<String?>(null)
    val snackbar: StateFlow<String?> = _snackbar.asStateFlow()

    private val _pendingTool = MutableStateFlow<PendingToolAction?>(null)
    val pendingTool: StateFlow<PendingToolAction?> = _pendingTool.asStateFlow()

    private val _studioDraft = MutableStateFlow("")
    val studioDraft: StateFlow<String> = _studioDraft.asStateFlow()

    private val _studioDraftLoading = MutableStateFlow(false)
    val studioDraftLoading: StateFlow<Boolean> = _studioDraftLoading.asStateFlow()

    private val _studioError = MutableStateFlow<String?>(null)
    val studioError: StateFlow<String?> = _studioError.asStateFlow()

    private val _studioImage = MutableStateFlow(StudioImageState())
    val studioImage: StateFlow<StudioImageState> = _studioImage.asStateFlow()

    private val _lessonLoading = MutableStateFlow(false)
    val lessonLoading: StateFlow<Boolean> = _lessonLoading.asStateFlow()

    private val _activeLesson = MutableStateFlow<ClassroomLesson?>(null)
    val activeLesson: StateFlow<ClassroomLesson?> = _activeLesson.asStateFlow()

    private val _researchOutput = MutableStateFlow("")
    val researchOutput: StateFlow<String> = _researchOutput.asStateFlow()

    private val _researchLoading = MutableStateFlow(false)
    val researchLoading: StateFlow<Boolean> = _researchLoading.asStateFlow()

    private val _codeOutput = MutableStateFlow("")
    val codeOutput: StateFlow<String> = _codeOutput.asStateFlow()

    private val _codeLoading = MutableStateFlow(false)
    val codeLoading: StateFlow<Boolean> = _codeLoading.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, displayName, userEmail, photoUrl)
                .onFailure { _snackbar.value = "Profile sync warning: ${it.localizedMessage}" }
        }
        viewModelScope.launch {
            combine(localPrefs.selectedVoiceName, voiceEngine.availableVoices) { saved, voices ->
                if (!saved.isNullOrBlank() && voices.any { it.id == saved }) saved else null
            }.collect { match ->
                if (match != null && voiceEngine.selectedVoiceId.value != match) {
                    voiceEngine.selectVoice(match)
                }
            }
        }
        voiceEngine.setOnSpeechQueueFinished {
            handleSpeechQueueCompleted()
        }
    }

    fun consumeSnackbar() {
        _snackbar.value = null
    }

    fun clearChatError() {
        _chatError.value = null
    }

    fun clearVoiceError() {
        voiceEngine.clearError()
    }

    fun selectConversation(conversationId: String?) {
        _activeConversationId.value = conversationId
        _chatError.value = null
    }

    fun startNewConversation() {
        _activeConversationId.value = null
        _chatError.value = null
    }

    fun renameConversation(conversationId: String, title: String) {
        viewModelScope.launch {
            repository.renameConversation(currentUserId, conversationId, title)
                .onSuccess { _snackbar.value = "Conversation renamed." }
                .onFailure { _snackbar.value = it.localizedMessage ?: "Rename failed." }
        }
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            if (_activeConversationId.value == conversationId) {
                _activeConversationId.value = null
            }
            repository.deleteConversation(currentUserId, conversationId)
                .onSuccess { _snackbar.value = "Conversation deleted." }
                .onFailure { _snackbar.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    fun sendNancyMessage(
        text: String,
        attachedBitmap: Bitmap? = null,
        attachmentLabel: String? = null,
    ) {
        val clean = text.trim()
        if (clean.isEmpty() && attachedBitmap == null) return
        val prompt = clean.ifEmpty { "Please analyze this attached image." }
        if (_isSending.value) return

        viewModelScope.launch {
            _isSending.value = true
            _chatError.value = null
            _streamingReply.value = null
            try {
                val convId = _activeConversationId.value ?: run {
                    val title = prompt.take(44)
                    val res = repository.createConversation(currentUserId, title, prompt)
                    val newId = res.getOrElse {
                        _chatError.value = it.localizedMessage ?: "Failed to create conversation."
                        return@launch
                    }
                    _activeConversationId.value = newId
                    newId
                }

                val existingMessages = (activeMessagesState.value as? StreamState.Ready)?.data.orEmpty()
                val isFirst = existingMessages.isEmpty()

                repository.appendMessage(
                    userId = currentUserId,
                    conversationId = convId,
                    role = "user",
                    text = prompt,
                    hasAttachment = attachedBitmap != null,
                    attachmentLabel = attachmentLabel,
                    autoTitle = if (isFirst) prompt.take(48) else null,
                ).getOrElse {
                    _chatError.value = it.localizedMessage ?: "Failed to save message."
                    return@launch
                }

                // Check unified tool routing
                val detectedTool = aiRouter.detectToolIntent(prompt)
                if (detectedTool == "device_control" || detectedTool == "social_publish" || detectedTool == "website_deploy") {
                    _pendingTool.value = PendingToolAction(
                        toolName = detectedTool,
                        summary = when (detectedTool) {
                            "device_control" -> "Execute smart-home command (Home Assistant / ESP32-S3 currently awaiting credentials)."
                            "social_publish" -> "Publish social post (OAuth provider currently awaiting credentials)."
                            else -> "Deploy website to Cloudflare Pages (API credentials currently awaiting setup)."
                        },
                        rawRequest = prompt,
                    )
                }

                // Build compact memory context from owner's Firestore memories
                val memories = (memoriesState.value as? StreamState.Ready)?.data.orEmpty().take(8)
                val memoryContext = if (memories.isNotEmpty()) {
                    memories.joinToString("\n") { "- [${it.category}] ${it.content}" }
                } else ""

                // Build Gemini chat history from recent messages
                val history = existingMessages.takeLast(12).mapNotNull { msg ->
                    when (msg.role) {
                        "user" -> content("user") { text(msg.text) }
                        "model" -> content("model") { text(msg.text) }
                        else -> null
                    }
                }

                val (reply, modelUsed) = aiRouter.streamChatReply(
                    history = history,
                    userPrompt = prompt,
                    attachedBitmap = attachedBitmap,
                    memoryContext = memoryContext,
                    onChunk = { partial ->
                        _streamingReply.value = partial
                    },
                )

                val finalText = reply.trim()
                if (finalText.isBlank()) {
                    _chatError.value = "Nancy returned an empty response. Please try again."
                } else {
                    repository.appendMessage(
                        userId = currentUserId,
                        conversationId = convId,
                        role = "model",
                        text = finalText,
                        toolName = detectedTool,
                        toolStatus = if (detectedTool in listOf("device_control", "social_publish", "website_deploy")) {
                            "awaiting_credentials"
                        } else if (detectedTool != null) "detected" else null,
                        providerUsed = modelUsed,
                        memoryUsed = if (memories.isNotEmpty()) "${memories.size} memory note(s) consulted" else null,
                    )
                    if (detectedTool == "memory_save") {
                        val stripped = prompt
                            .replace(Regex("(?i)(nancy,?)?\\s*(please\\s*)?(remember|save to memory)\\s*(that|:)?"), "")
                            .trim()
                        if (stripped.isNotEmpty()) {
                            repository.saveMemory(currentUserId, stripped, "preference", "Nancy Chat")
                            repository.logAudit(currentUserId, "Auto-save memory", "memory_save", "success", stripped)
                        }
                    }
                    if (autoSpeak.value) {
                        val profile = (profileState.value as? StreamState.Ready)?.data
                        voiceEngine.speak(
                            finalText,
                            rate = (profile?.voiceSpeechRate ?: 1.0).toFloat(),
                            pitch = (profile?.voicePitch ?: 1.0).toFloat(),
                        )
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Nancy reply timed out", e)
                _chatError.value = "Response timed out. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Nancy chat error", e)
                _chatError.value = e.localizedMessage ?: "Failed to reach Nancy AI."
            } finally {
                _streamingReply.value = null
                _isSending.value = false
            }
        }
    }

    fun confirmPendingTool() {
        val action = _pendingTool.value ?: return
        _pendingTool.value = null
        viewModelScope.launch {
            val outcome = if (action.toolName in listOf("device_control", "social_publish", "website_deploy")) {
                "awaiting_credentials"
            } else "success"
            repository.logAudit(
                userId = currentUserId,
                action = action.rawRequest.take(110),
                toolName = action.toolName,
                outcome = outcome,
                details = action.summary,
            )
            _snackbar.value = if (outcome == "awaiting_credentials") {
                "Logged in audit history — ${action.toolName} is awaiting external credentials."
            } else {
                "Action confirmed and recorded."
            }
        }
    }

    fun dismissPendingTool() {
        val action = _pendingTool.value ?: return
        _pendingTool.value = null
        viewModelScope.launch {
            repository.logAudit(
                userId = currentUserId,
                action = action.rawRequest.take(110),
                toolName = action.toolName,
                outcome = "cancelled",
                details = "User cancelled confirmation prompt.",
            )
        }
    }

    // --- VOICE & LIVE CONVERSATION ---
    fun startVoiceCapture(
        onPartial: (String) -> Unit,
        onFinal: (String) -> Unit,
        onNoSpeech: (() -> Unit)? = null,
    ) {
        voiceEngine.startListening(onPartial, onFinal, onNoSpeech)
    }

    fun stopVoiceCapture() = voiceEngine.stopListening()

    fun selectTtsVoice(voiceId: String) {
        voiceEngine.selectVoice(voiceId)
        viewModelScope.launch {
            localPrefs.setSelectedVoiceName(voiceId)
        }
    }

    fun startLiveVoiceSession() {
        voiceFollowupJob?.cancel()
        _liveVoiceActive.value = true
        _isMicMuted.value = false
        _chatError.value = null
        voiceEngine.clearError()
        _liveUserTranscript.value = ""
        _liveNancyCaption.value = ""
        listenNextTurn()
    }

    fun endLiveVoiceSession() {
        _liveVoiceActive.value = false
        isVoiceStreamActive = false
        voiceJob?.cancel()
        voiceJob = null
        voiceFollowupJob?.cancel()
        voiceFollowupJob = null
        voiceEngine.stopListening()
        voiceEngine.stopSpeaking()
        _streamingReply.value = null
        _isSending.value = false
        _voicePhase.value = VoiceTurnPhase.IDLE
    }

    fun toggleMicMute() {
        val nextMuted = !_isMicMuted.value
        _isMicMuted.value = nextMuted
        if (nextMuted) {
            voiceFollowupJob?.cancel()
            voiceEngine.stopListening()
            if (!isVoiceStreamActive && !voiceEngine.speakingState.value) {
                _voicePhase.value = VoiceTurnPhase.PAUSED
            }
        } else if (_liveVoiceActive.value && !isVoiceStreamActive && !voiceEngine.speakingState.value) {
            listenNextTurn()
        }
    }

    fun toggleHandsFree() {
        val next = !_handsFreeEnabled.value
        _handsFreeEnabled.value = next
        if (next && _liveVoiceActive.value && !_isMicMuted.value && !isVoiceStreamActive &&
            !voiceEngine.speakingState.value && !voiceEngine.listeningState.value
        ) {
            listenNextTurn()
        }
    }

    fun interruptAndListen() {
        voiceFollowupJob?.cancel()
        voiceJob?.cancel()
        voiceJob = null
        isVoiceStreamActive = false
        _streamingReply.value = null
        _isSending.value = false
        _liveNancyCaption.value = ""
        _liveUserTranscript.value = ""
        voiceEngine.stopSpeaking()
        if (!_liveVoiceActive.value) {
            _liveVoiceActive.value = true
        }
        _isMicMuted.value = false
        listenNextTurn()
    }

    private fun handleSpeechQueueCompleted() {
        if (!_liveVoiceActive.value || isVoiceStreamActive) return
        if (_handsFreeEnabled.value && !_isMicMuted.value) {
            scheduleNextListen(350L)
        } else {
            _voicePhase.value = if (_isMicMuted.value) VoiceTurnPhase.PAUSED else VoiceTurnPhase.IDLE
        }
    }

    private fun scheduleNextListen(delayMs: Long) {
        voiceFollowupJob?.cancel()
        voiceFollowupJob = viewModelScope.launch {
            delay(delayMs)
            if (_liveVoiceActive.value && _handsFreeEnabled.value && !_isMicMuted.value &&
                !isVoiceStreamActive && !voiceEngine.speakingState.value
            ) {
                listenNextTurn()
            }
        }
    }

    private fun listenNextTurn() {
        if (!_liveVoiceActive.value || _isMicMuted.value) return
        voiceFollowupJob?.cancel()
        _liveUserTranscript.value = ""
        _voicePhase.value = VoiceTurnPhase.LISTENING
        voiceEngine.startListening(
            onPartial = { partial ->
                _liveUserTranscript.value = partial
            },
            onFinal = { spoken ->
                _liveUserTranscript.value = spoken
                sendVoiceTurn(spoken)
            },
            onNoSpeech = {
                if (_liveVoiceActive.value && _handsFreeEnabled.value && !_isMicMuted.value) {
                    scheduleNextListen(450L)
                } else if (_liveVoiceActive.value) {
                    _voicePhase.value = if (_isMicMuted.value) VoiceTurnPhase.PAUSED else VoiceTurnPhase.IDLE
                }
            },
        )
    }

    private fun drainCompletedSentences(fullText: String, forceFlush: Boolean): List<String> {
        if (spokenCharCursor >= fullText.length) return emptyList()
        val chunks = mutableListOf<String>()
        val remaining = fullText.substring(spokenCharCursor)
        if (forceFlush) {
            val tail = remaining.trim()
            if (tail.isNotEmpty()) chunks.add(tail)
            spokenCharCursor = fullText.length
            return chunks
        }
        val sentenceRegex = Regex("[^.!?\\n]+(?:[.!?](?=\\s)|\\n+)")
        var consumed = 0
        for (match in sentenceRegex.findAll(remaining)) {
            if (match.range.first != consumed) break
            val piece = match.value.trim()
            if (piece.length >= 3) {
                chunks.add(piece)
            }
            consumed = match.range.last + 1
        }
        val leftover = remaining.substring(consumed)
        if (leftover.length >= 140) {
            val splitIdx = leftover.lastIndexOf(' ', 140)
            if (splitIdx > 20) {
                chunks.add(leftover.substring(0, splitIdx).trim())
                consumed += splitIdx + 1
            }
        }
        spokenCharCursor += consumed
        return chunks
    }

    private fun sendVoiceTurn(spokenText: String) {
        val prompt = spokenText.trim()
        if (prompt.isEmpty()) {
            if (_liveVoiceActive.value && _handsFreeEnabled.value && !_isMicMuted.value) {
                scheduleNextListen(350L)
            }
            return
        }
        voiceJob?.cancel()
        voiceJob = viewModelScope.launch {
            _isSending.value = true
            isVoiceStreamActive = true
            spokenCharCursor = 0
            _chatError.value = null
            _streamingReply.value = null
            _liveNancyCaption.value = ""
            _voicePhase.value = VoiceTurnPhase.THINKING

            val profile = (profileState.value as? StreamState.Ready)?.data
            val rate = (profile?.voiceSpeechRate ?: 1.0).toFloat()
            val pitch = (profile?.voicePitch ?: 1.0).toFloat()
            var enqueuedAnySpeech = false

            try {
                val convId = _activeConversationId.value ?: run {
                    val res = repository.createConversation(currentUserId, prompt.take(44), prompt)
                    val newId = res.getOrElse {
                        _chatError.value = it.localizedMessage ?: "Failed to create conversation."
                        _voicePhase.value = VoiceTurnPhase.ERROR
                        return@launch
                    }
                    _activeConversationId.value = newId
                    newId
                }

                val existingMessages = (activeMessagesState.value as? StreamState.Ready)?.data.orEmpty()
                val isFirst = existingMessages.isEmpty()

                repository.appendMessage(
                    userId = currentUserId,
                    conversationId = convId,
                    role = "user",
                    text = prompt,
                    hasAttachment = false,
                    attachmentLabel = null,
                    autoTitle = if (isFirst) prompt.take(48) else null,
                ).getOrElse {
                    _chatError.value = it.localizedMessage ?: "Failed to save spoken message."
                    _voicePhase.value = VoiceTurnPhase.ERROR
                    return@launch
                }

                val detectedTool = aiRouter.detectToolIntent(prompt)
                if (detectedTool == "device_control" || detectedTool == "social_publish" || detectedTool == "website_deploy") {
                    _pendingTool.value = PendingToolAction(
                        toolName = detectedTool,
                        summary = when (detectedTool) {
                            "device_control" -> "Execute smart-home command (Home Assistant / ESP32-S3 currently awaiting credentials)."
                            "social_publish" -> "Publish social post (OAuth provider currently awaiting credentials)."
                            else -> "Deploy website to Cloudflare Pages (API credentials currently awaiting setup)."
                        },
                        rawRequest = prompt,
                    )
                }

                val memories = (memoriesState.value as? StreamState.Ready)?.data.orEmpty().take(8)
                val memoryContext = if (memories.isNotEmpty()) {
                    memories.joinToString("\n") { "- [${it.category}] ${it.content}" }
                } else ""

                val history = existingMessages.takeLast(12).mapNotNull { msg ->
                    when (msg.role) {
                        "user" -> content("user") { text(msg.text) }
                        "model" -> content("model") { text(msg.text) }
                        else -> null
                    }
                }

                val (reply, modelUsed) = aiRouter.streamChatReply(
                    history = history,
                    userPrompt = prompt,
                    attachedBitmap = null,
                    memoryContext = memoryContext,
                    onChunk = { partial ->
                        _streamingReply.value = partial
                        _liveNancyCaption.value = partial
                        val sentences = drainCompletedSentences(partial, forceFlush = false)
                        sentences.forEach { sentence ->
                            _voicePhase.value = VoiceTurnPhase.SPEAKING
                            voiceEngine.speakQueued(sentence, rate = rate, pitch = pitch)
                            enqueuedAnySpeech = true
                        }
                    },
                )

                val finalText = reply.trim()
                if (finalText.isBlank()) {
                    _chatError.value = "Nancy returned an empty response. Please try again."
                    _voicePhase.value = VoiceTurnPhase.ERROR
                } else {
                    _liveNancyCaption.value = finalText
                    val tailChunks = drainCompletedSentences(finalText, forceFlush = true)
                    tailChunks.forEach { chunk ->
                        _voicePhase.value = VoiceTurnPhase.SPEAKING
                        voiceEngine.speakQueued(chunk, rate = rate, pitch = pitch)
                        enqueuedAnySpeech = true
                    }

                    repository.appendMessage(
                        userId = currentUserId,
                        conversationId = convId,
                        role = "model",
                        text = finalText,
                        toolName = detectedTool,
                        toolStatus = if (detectedTool in listOf("device_control", "social_publish", "website_deploy")) {
                            "awaiting_credentials"
                        } else if (detectedTool != null) "detected" else null,
                        providerUsed = modelUsed,
                        memoryUsed = if (memories.isNotEmpty()) "${memories.size} memory note(s) consulted" else null,
                    )
                    if (detectedTool == "memory_save") {
                        val stripped = prompt
                            .replace(Regex("(?i)(nancy,?)?\\s*(please\\s*)?(remember|save to memory)\\s*(that|:)?"), "")
                            .trim()
                        if (stripped.isNotEmpty()) {
                            repository.saveMemory(currentUserId, stripped, "preference", "Nancy Live Voice")
                            repository.logAudit(currentUserId, "Auto-save memory (voice)", "memory_save", "success", stripped)
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Voice turn timed out", e)
                _chatError.value = "Voice reply timed out. Tap Talk Now to retry."
                _voicePhase.value = VoiceTurnPhase.ERROR
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice turn error", e)
                _chatError.value = e.localizedMessage ?: "Failed to reach Nancy AI."
                _voicePhase.value = VoiceTurnPhase.ERROR
            } finally {
                isVoiceStreamActive = false
                _streamingReply.value = null
                _isSending.value = false
                if (_liveVoiceActive.value && !voiceEngine.speakingState.value && !enqueuedAnySpeech) {
                    if (_voicePhase.value != VoiceTurnPhase.ERROR && _handsFreeEnabled.value && !_isMicMuted.value) {
                        scheduleNextListen(500L)
                    } else if (_voicePhase.value != VoiceTurnPhase.ERROR) {
                        _voicePhase.value = if (_isMicMuted.value) VoiceTurnPhase.PAUSED else VoiceTurnPhase.IDLE
                    }
                } else if (_liveVoiceActive.value && enqueuedAnySpeech && !voiceEngine.speakingState.value) {
                    // Handle case where queued utterances already finished before finally block ran.
                    handleSpeechQueueCompleted()
                }
            }
        }
    }

    fun speakText(text: String) {
        val profile = (profileState.value as? StreamState.Ready)?.data
        voiceEngine.speak(
            text = text,
            rate = (profile?.voiceSpeechRate ?: 1.0).toFloat(),
            pitch = (profile?.voicePitch ?: 1.0).toFloat(),
        )
    }

    fun stopSpeaking() = voiceEngine.stopSpeaking()

    fun setAutoSpeak(enabled: Boolean) {
        viewModelScope.launch { localPrefs.setAutoSpeak(enabled) }
    }

    fun setCaptionsEnabled(enabled: Boolean) {
        viewModelScope.launch { localPrefs.setCaptionsEnabled(enabled) }
    }

    fun savePrivateAvatarUri(uri: String?) {
        viewModelScope.launch {
            localPrefs.setPrivateAvatarUri(uri)
            if (uri != null) {
                val profile = (profileState.value as? StreamState.Ready)?.data
                repository.updateAvatarAndVoice(
                    userId = currentUserId,
                    selectedAvatarId = "private_upload",
                    speechRate = profile?.voiceSpeechRate ?: 1.0,
                    pitch = profile?.voicePitch ?: 1.0,
                    preferredProvider = profile?.preferredProvider ?: "gemini-4-hydrogen",
                )
                _snackbar.value = "Private avatar saved locally (never shared)."
            }
        }
    }

    fun updateAvatarAndVoiceSettings(avatarId: String, rate: Double, pitch: Double, provider: String) {
        viewModelScope.launch {
            repository.updateAvatarAndVoice(currentUserId, avatarId, rate, pitch, provider)
                .onSuccess { _snackbar.value = "Avatar & voice preferences saved." }
                .onFailure { _snackbar.value = it.localizedMessage ?: "Update failed." }
        }
    }

    // --- MEMORY ---
    fun addMemory(content: String, category: String) {
        viewModelScope.launch {
            repository.saveMemory(currentUserId, content, category, "Manual Entry")
                .onSuccess { _snackbar.value = "Saved to private memory." }
                .onFailure { _snackbar.value = it.localizedMessage ?: "Failed to save memory." }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(currentUserId, memoryId)
                .onSuccess { _snackbar.value = "Memory removed." }
                .onFailure { _snackbar.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    // --- TASKS ---
    fun createTask(name: String, description: String, schedule: String, requiresApproval: Boolean) {
        viewModelScope.launch {
            repository.createTask(currentUserId, name, description, schedule, requiresApproval)
                .onSuccess { _snackbar.value = "Task saved to Firestore." }
                .onFailure { _snackbar.value = it.localizedMessage ?: "Failed to create task." }
        }
    }

    fun updateTaskStatus(taskId: String, status: String) {
        viewModelScope.launch {
            repository.updateTaskStatus(currentUserId, taskId, status)
                .onFailure { _snackbar.value = it.localizedMessage ?: "Failed to update task." }
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            repository.deleteTask(currentUserId, taskId)
                .onFailure { _snackbar.value = it.localizedMessage ?: "Failed to delete task." }
        }
    }

    // --- CREATE STUDIO ---
    fun generateStudioDraft(jobType: String, prompt: String, style: String, aspectRatio: String) {
        if (prompt.isBlank() || _studioDraftLoading.value) return
        viewModelScope.launch {
            _studioDraftLoading.value = true
            _studioError.value = null
            _studioDraft.value = ""
            val jobId = repository.createCreativeJob(
                userId = currentUserId,
                jobType = jobType,
                prompt = prompt,
                style = style,
                aspectRatio = aspectRatio,
                provider = "gemini-4-hydrogen",
                status = "processing",
            ).getOrNull()

            try {
                val framed = "Create a polished $jobType brief/output.\nStyle: $style | Aspect Ratio: $aspectRatio\nRequest: $prompt"
                val (output, _) = aiRouter.streamStudioDraft(framed) { partial ->
                    _studioDraft.value = partial
                }
                if (jobId != null) {
                    repository.updateCreativeJob(currentUserId, jobId, "completed", outputSummary = output)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Creative draft failed."
                _studioError.value = msg
                if (jobId != null) {
                    repository.updateCreativeJob(currentUserId, jobId, "failed", errorMessage = msg)
                }
            } finally {
                _studioDraftLoading.value = false
            }
        }
    }

    fun generateStudioImage(prompt: String, style: String, aspectRatio: String) {
        if (prompt.isBlank() || _studioImage.value.loading) return
        val profile = (profileState.value as? StreamState.Ready)?.data
        val quota = profile?.dailyImageQuota ?: 5L
        val used = profile?.imagesUsedToday ?: 0L
        if (used >= quota) {
            _studioImage.value = StudioImageState(
                error = "Daily free image quota reached ($used/$quota). Resets tomorrow or adjust via Admin.",
            )
            return
        }

        viewModelScope.launch {
            _studioImage.value = StudioImageState(loading = true)
            val jobId = repository.createCreativeJob(
                userId = currentUserId,
                jobType = "image",
                prompt = prompt,
                style = style,
                aspectRatio = aspectRatio,
                provider = "gemini-nano-banana-2.1",
                status = "processing",
            ).getOrNull()
            try {
                val bitmap = aiRouter.generateImage("$prompt. Style: $style. Aspect: $aspectRatio.")
                _studioImage.value = StudioImageState(loading = false, bitmap = bitmap)
                repository.incrementImageUsage(currentUserId)
                if (jobId != null) {
                    repository.updateCreativeJob(
                        currentUserId,
                        jobId,
                        "completed",
                        outputSummary = "Generated image via gemini-nano-banana-2.1",
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val msg = e.localizedMessage ?: "Image generation failed (may require Firebase Blaze plan)."
                _studioImage.value = StudioImageState(loading = false, error = msg)
                if (jobId != null) {
                    repository.updateCreativeJob(currentUserId, jobId, "failed", errorMessage = msg)
                }
            }
        }
    }

    // --- CLASSROOM ---
    fun selectLesson(lesson: ClassroomLesson?) {
        _activeLesson.value = lesson
    }

    fun generateLesson(topic: String, level: String) {
        if (topic.isBlank() || _lessonLoading.value) return
        viewModelScope.launch {
            _lessonLoading.value = true
            try {
                val (plan, _) = aiRouter.generateStructuredLesson(topic, level)
                val qSummary = plan.questions.mapIndexed { idx, q -> "${idx + 1}. $q" }.joinToString("\n\n")
                val lessonId = repository.saveLesson(
                    userId = currentUserId,
                    topic = plan.topic,
                    level = plan.level,
                    outline = plan.outline,
                    boardContent = plan.boardContent,
                    questionsSummary = qSummary,
                    score = 0L,
                    totalQuestions = plan.questions.size.toLong(),
                    status = "in_progress",
                ).getOrNull()
                _activeLesson.value = ClassroomLesson(
                    id = lessonId.orEmpty(),
                    userId = currentUserId,
                    topic = plan.topic,
                    level = plan.level,
                    outline = plan.outline,
                    boardContent = plan.boardContent,
                    questionsSummary = qSummary,
                    totalQuestions = plan.questions.size.toLong(),
                    status = "in_progress",
                )
                _snackbar.value = "Lesson created and saved to My Learning."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _snackbar.value = e.localizedMessage ?: "Lesson generation failed."
            } finally {
                _lessonLoading.value = false
            }
        }
    }

    fun markLessonComplete(lessonId: String, score: Long, totalQuestions: Long) {
        if (lessonId.isBlank()) return
        viewModelScope.launch {
            repository.completeLesson(currentUserId, lessonId, score, totalQuestions)
                .onSuccess {
                    _activeLesson.value = _activeLesson.value?.copy(score = score, status = "completed")
                    _snackbar.value = "Progress saved to My Learning!"
                }
                .onFailure { _snackbar.value = it.localizedMessage ?: "Failed to save score." }
        }
    }

    // --- RESEARCH & CODE ---
    fun runResearchBrief(query: String) {
        if (query.isBlank() || _researchLoading.value) return
        viewModelScope.launch {
            _researchLoading.value = true
            _researchOutput.value = ""
            try {
                val prompt = "Prepare a structured research brief for: '$query'. " +
                    "Include key findings, competing viewpoints, recommended primary databases (OpenAlex, Crossref, arXiv, PubMed, World Bank) to cross-check, and be explicit that live web browsing is not connected in this mobile build (never invent URLs or fake citations)."
                aiRouter.streamStudioDraft(prompt) { partial ->
                    _researchOutput.value = partial
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _researchOutput.value = "Error: ${e.localizedMessage ?: "Research request failed."}"
            } finally {
                _researchLoading.value = false
            }
        }
    }

    fun runCodeAssist(spec: String) {
        if (spec.isBlank() || _codeLoading.value) return
        viewModelScope.launch {
            _codeLoading.value = true
            _codeOutput.value = ""
            try {
                val prompt = "Generate clean, modular code or a responsive HTML/CSS/JS snippet for: '$spec'. " +
                    "Include a concise validation checklist. Note: Cloudflare Pages publishing requires server-side credentials."
                aiRouter.streamStudioDraft(prompt) { partial ->
                    _codeOutput.value = partial
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _codeOutput.value = "Error: ${e.localizedMessage ?: "Code generation failed."}"
            } finally {
                _codeLoading.value = false
            }
        }
    }

    // --- DEVICES ---
    fun registerDevice(name: String, room: String, protocol: String, notes: String) {
        val status = if (protocol == "esp32_s3" || protocol == "camera") "awaiting_hardware" else "awaiting_credentials"
        viewModelScope.launch {
            repository.addDevice(currentUserId, name, room, protocol, status, notes.ifBlank { null })
                .onSuccess { _snackbar.value = "Device saved (marked $status until paired)." }
                .onFailure { _snackbar.value = it.localizedMessage ?: "Failed to save device." }
        }
    }

    fun removeDevice(deviceId: String) {
        viewModelScope.launch {
            repository.deleteDevice(currentUserId, deviceId)
                .onFailure { _snackbar.value = it.localizedMessage ?: "Delete failed." }
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceJob?.cancel()
        voiceFollowupJob?.cancel()
        voiceEngine.setOnSpeechQueueFinished(null)
        voiceEngine.release()
    }
}
