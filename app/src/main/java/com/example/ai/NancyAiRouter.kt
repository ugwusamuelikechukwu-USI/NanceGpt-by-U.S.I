package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "NancyAiRouter"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val IMAGE_MODEL = "gemini-nano-banana-2.1"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L

private val TRANSIENT_CODES = Regex("\\b(?:429|503|504)\\b")
private val FATAL_CODES = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_TERMS = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class ProviderHealth(
    val providerId: String,
    val service: String,
    val status: String,
    val lastSuccessAt: Long? = null,
    val lastError: String? = null,
    val fallbackName: String? = null,
    val totalRequests: Int = 0,
)

data class StructuredLessonPlan(
    val topic: String,
    val level: String,
    val outline: String,
    val boardContent: String,
    val questions: List<String>,
)

class NancyAiRouter {
    private val systemPrompt = content {
        text(
            "You are Nancy, the unified AI companion for NANCEGPT. " +
                "Be warm, poised, clear, and honest. " +
                "Never pretend external devices, social accounts, bookings, payments, " +
                "or live web deployments succeeded when integrations are awaiting credentials. " +
                "Use provided memory notes subtly when helpful and keep replies concise for mobile and voice.",
        )
    }

    private fun buildChatModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
        )

    private val primaryChat by lazy { buildChatModel(PRIMARY_MODEL, ThinkingLevel.LOW) }
    private val fallbackChat by lazy { buildChatModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL) }

    private val lessonSchema = Schema.obj(
        properties = mapOf(
            "topic" to Schema.string("Lesson title"),
            "level" to Schema.string("Target learner level"),
            "outline" to Schema.string("Numbered teaching outline"),
            "boardContent" to Schema.string("Visual board notes, equations, and text diagrams"),
            "questions" to Schema.array(
                items = Schema.string(),
                description = "Four assessment questions",
            ),
        ),
    )

    private fun lessonConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = lessonSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryLesson by lazy {
        Firebase.ai.generativeModel(PRIMARY_MODEL, generationConfig = lessonConfig(ThinkingLevel.LOW))
    }
    private val fallbackLesson by lazy {
        Firebase.ai.generativeModel(FALLBACK_MODEL, generationConfig = lessonConfig(ThinkingLevel.MINIMAL))
    }

    private val imageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
            },
        )
    }

    private val _healthState = MutableStateFlow(
        listOf(
            ProviderHealth(PRIMARY_MODEL, "Reasoning & Multimodal Chat", "working", fallbackName = FALLBACK_MODEL),
            ProviderHealth(FALLBACK_MODEL, "Fast Failover Model", "resting", fallbackName = "None"),
            ProviderHealth(IMAGE_MODEL, "Studio Images (Blaze Plan)", "resting", fallbackName = "None"),
            ProviderHealth("home-assistant", "Smart Home & ESP32-S3", "awaiting_credentials"),
            ProviderHealth("neural-lipsync", "Audio-Driven Facial Animation", "awaiting_credentials"),
            ProviderHealth("cloudflare-pages", "Website Deployment", "awaiting_credentials"),
        ),
    )
    val healthState: StateFlow<List<ProviderHealth>> = _healthState.asStateFlow()

    private fun recordHealth(id: String, status: String, error: String? = null, hit: Boolean = false) {
        _healthState.value = _healthState.value.map { entry ->
            if (entry.providerId != id) entry
            else entry.copy(
                status = status,
                lastSuccessAt = if (status == "working") System.currentTimeMillis() else entry.lastSuccessAt,
                lastError = if (status == "working") null else error ?: entry.lastError,
                totalRequests = if (hit) entry.totalRequests + 1 else entry.totalRequests,
            )
        }
    }

    private fun isRetryable(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val lower = e.message.orEmpty().lowercase()
            if ("app check" in lower || FATAL_CODES.containsMatchIn(lower)) return false
            return TRANSIENT_CODES.containsMatchIn(lower) || TRANSIENT_TERMS.any { it in lower }
        }
        return false
    }

    private suspend fun <T> withFailover(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        action: suspend (GenerativeModel) -> T,
    ): Pair<T, String> {
        try {
            val out = withTimeout(PRIMARY_TIMEOUT_MS) { action(primary) }
            recordHealth(PRIMARY_MODEL, "working", hit = true)
            return out to PRIMARY_MODEL
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary timed out; switching to $FALLBACK_MODEL", e)
            recordHealth(PRIMARY_MODEL, "resting", error = "Primary timeout")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isRetryable(e)) {
                recordHealth(PRIMARY_MODEL, "failed", error = e.localizedMessage)
                throw e
            }
            Log.w(TAG, "Primary transient failure; switching to $FALLBACK_MODEL", e)
            recordHealth(PRIMARY_MODEL, "resting", error = e.localizedMessage)
        }
        val fallbackOut = withTimeout(FALLBACK_TIMEOUT_MS) { action(fallback) }
        recordHealth(FALLBACK_MODEL, "working", hit = true)
        return fallbackOut to FALLBACK_MODEL
    }

    suspend fun streamChatReply(
        history: List<Content>,
        userPrompt: String,
        attachedBitmap: Bitmap?,
        memoryContext: String,
        onChunk: (String) -> Unit,
    ): Pair<String, String> {
        val composed = content("user") {
            if (attachedBitmap != null) image(attachedBitmap)
            if (memoryContext.isNotBlank()) {
                text("MEMORY CONTEXT:\n$memoryContext\n\nREQUEST:\n$userPrompt")
            } else {
                text(userPrompt)
            }
        }
        return withFailover(primaryChat, fallbackChat) { model ->
            val chat = model.startChat(history = history)
            val sb = StringBuilder()
            chat.sendMessageStream(composed).collect { chunk ->
                val part = chunk.text
                if (!part.isNullOrEmpty()) {
                    sb.append(part)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun streamStudioDraft(prompt: String, onChunk: (String) -> Unit): Pair<String, String> =
        withFailover(primaryChat, fallbackChat) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val part = chunk.text
                if (!part.isNullOrEmpty()) {
                    sb.append(part)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }

    suspend fun generateStructuredLesson(topic: String, level: String): Pair<StructuredLessonPlan, String> {
        val prompt = "Build a clear Classroom lesson for '$topic' at level '$level' with outline, visual board notes, and 4 assessment questions."
        val (rawJson, usedModel) = withFailover(primaryLesson, fallbackLesson) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        val obj = JSONObject(rawJson)
        val arr = obj.getJSONArray("questions")
        val qs = (0 until arr.length()).map { arr.getString(it) }
        return StructuredLessonPlan(
            topic = obj.optString("topic", topic),
            level = obj.optString("level", level),
            outline = obj.optString("outline", ""),
            boardContent = obj.optString("boardContent", ""),
            questions = qs,
        ) to usedModel
    }

    suspend fun generateImage(prompt: String): Bitmap = try {
        val bmp = withTimeout(IMAGE_TIMEOUT_MS) {
            val res = imageModel.generateContent(prompt)
            res.candidates.firstOrNull()?.content?.parts
                ?.filterIsInstance<ImagePart>()?.firstOrNull()?.image
        } ?: throw IllegalStateException("No image was returned by the model.")
        recordHealth(IMAGE_MODEL, "working", hit = true)
        bmp
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        recordHealth(IMAGE_MODEL, "failed", error = e.localizedMessage)
        throw e
    }

    fun detectToolIntent(message: String): String? {
        val lower = message.lowercase()
        return when {
            lower.contains("remember ") || lower.contains("save to memory") -> "memory_save"
            lower.contains("turn on ") || lower.contains("turn off ") || lower.contains("relay") || lower.contains("esp32") || lower.contains("home assistant") -> "device_control"
            lower.contains("schedule ") || lower.contains("remind me") || lower.contains("automate ") -> "task_create"
            lower.contains("publish to ") || lower.contains("post to ") -> "social_publish"
            lower.contains("deploy website") || lower.contains("cloudflare") -> "website_deploy"
            lower.contains("teach me ") || lower.contains("lesson on ") -> "classroom_plan"
            lower.contains("research ") -> "research_brief"
            else -> null
        }
    }
}
