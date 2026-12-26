package com.example.data

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String? = null,
    val photoUrl: String? = null,
    val selectedAvatarId: String = AvatarCatalog.OFFICIAL_ID,
    val voiceSpeechRate: Double = 1.0,
    val voicePitch: Double = 1.0,
    val preferredProvider: String = "gemini-4-hydrogen",
    val dailyImageQuota: Long = 5L,
    val imagesUsedToday: Long = 0L,
    val lastQuotaDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Conversation",
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    val activeTool: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val conversationId: String = "",
    val role: String = "user", // "user", "model", "tool"
    val text: String = "",
    val toolName: String? = null,
    val toolStatus: String? = null,
    val providerUsed: String? = null,
    val memoryUsed: String? = null,
    val hasAttachment: Boolean = false,
    val attachmentLabel: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class MemoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val content: String = "",
    val category: String = "preference", // preference, fact, project, pattern, correction
    val source: String = "User",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AutomationTask(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val schedule: String = "Manual",
    val status: String = "active", // active, paused, awaiting_approval, completed
    val requiresApproval: Boolean = true,
    val lastRunNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ClassroomLesson(
    @DocumentId val id: String = "",
    val userId: String = "",
    val topic: String = "",
    val level: String = "Intermediate",
    val outline: String = "",
    val boardContent: String = "",
    val questionsSummary: String? = null,
    val score: Long = 0L,
    val totalQuestions: Long = 4L,
    val status: String = "in_progress", // in_progress, completed
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class CreativeJob(
    @DocumentId val id: String = "",
    val userId: String = "",
    val jobType: String = "image", // image, video, flyer, resume, document, content_plan
    val prompt: String = "",
    val style: String? = null,
    val aspectRatio: String? = null,
    val status: String = "queued", // queued, processing, completed, failed, cancelled
    val provider: String = "gemini-nano-banana-2.1",
    val outputSummary: String? = null,
    val errorMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class ConnectedDevice(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val room: String = "Home",
    val protocol: String = "home_assistant", // home_assistant, esp32_s3, mqtt, bluetooth, camera
    val endpointStatus: String = "awaiting_credentials", // awaiting_credentials, awaiting_hardware, offline, connected
    val notes: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val action: String = "",
    val toolName: String = "",
    val outcome: String = "success", // success, awaiting_credentials, denied, error, cancelled
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

enum class IntegrationState {
    ACTIVE,
    AWAITING_CREDENTIALS,
    AWAITING_HARDWARE,
    BLAZE_REQUIRED,
    LOCAL_ONLY,
}

data class IntegrationItem(
    val id: String,
    val name: String,
    val category: String,
    val state: IntegrationState,
    val detail: String,
    val requiredSetup: String,
)

data class AvatarProfile(
    val id: String,
    val name: String,
    val subtitle: String,
    val scopeLabel: String,
    @DrawableRes val portraitRes: Int,
)

object AvatarCatalog {
    const val OFFICIAL_ID = "nancy_official"
    const val ELENA_ID = "elena_exec"
    const val MAYA_ID = "maya_creative"
    const val PRIVATE_UPLOAD_ID = "private_upload"

    val builtInAvatars = listOf(
        AvatarProfile(
            id = OFFICIAL_ID,
            name = "Nancy",
            subtitle = "Official Public Avatar · Warm & Poised",
            scopeLabel = "Public",
            portraitRes = R.drawable.img_nancy_official_1798267293758,
        ),
        AvatarProfile(
            id = ELENA_ID,
            name = "Elena",
            subtitle = "Executive Advisor · Clear & Strategic",
            scopeLabel = "Selectable",
            portraitRes = R.drawable.img_nancy_alt_elena_1798267306884,
        ),
        AvatarProfile(
            id = MAYA_ID,
            name = "Maya",
            subtitle = "Creative Director · Expressive & Modern",
            scopeLabel = "Selectable",
            portraitRes = R.drawable.img_nancy_alt_maya_1798267308336,
        ),
    )

    fun resolve(avatarId: String): AvatarProfile =
        builtInAvatars.firstOrNull { it.id == avatarId } ?: builtInAvatars.first()
}

data class ToolDescriptor(
    val name: String,
    val description: String,
    val requiresConfirmation: Boolean,
    val executionState: IntegrationState,
)

object NancyToolRegistry {
    val tools = listOf(
        ToolDescriptor("memory_save", "Save a user preference, fact, or project note to Firestore memory", false, IntegrationState.ACTIVE),
        ToolDescriptor("task_create", "Create an automation task (approval-gated by default)", true, IntegrationState.ACTIVE),
        ToolDescriptor("classroom_plan", "Generate a structured lesson plan and teaching board", false, IntegrationState.ACTIVE),
        ToolDescriptor("research_brief", "Run structured multi-step research synthesis with source caveats", false, IntegrationState.ACTIVE),
        ToolDescriptor("creative_draft", "Draft flyers, resumes, content plans, or ad copy options", false, IntegrationState.ACTIVE),
        ToolDescriptor("device_control", "Send a Home Assistant / ESP32-S3 command", true, IntegrationState.AWAITING_CREDENTIALS),
        ToolDescriptor("social_publish", "Publish to Facebook, Instagram, X, LinkedIn, or Telegram", true, IntegrationState.AWAITING_CREDENTIALS),
        ToolDescriptor("website_deploy", "Deploy generated site via Cloudflare Pages", true, IntegrationState.AWAITING_CREDENTIALS),
    )
}

object IntegrationRegistry {
    val items = listOf(
        IntegrationItem(
            id = "firebase_ai",
            name = "Firebase AI Logic (Gemini)",
            category = "AI Reasoning & Multimodal",
            state = IntegrationState.ACTIVE,
            detail = "Primary: gemini-4-hydrogen (LOW) · Failover: gemini-3.5-flash-lite (MINIMAL).",
            requiredSetup = "Provisioned via App Check — no API key needed.",
        ),
        IntegrationItem(
            id = "firebase_auth",
            name = "Firebase Auth (Google Sign-In)",
            category = "Identity",
            state = IntegrationState.ACTIVE,
            detail = "Jetpack Credential Manager with single-option requests and strict UID isolation.",
            requiredSetup = "Provisioned and SHA-1 registered.",
        ),
        IntegrationItem(
            id = "firestore",
            name = "Cloud Firestore (Enterprise)",
            category = "Database",
            state = IntegrationState.ACTIVE,
            detail = "Named database storing profiles, conversations, memories, lessons, jobs, devices, and audit logs.",
            requiredSetup = "Security rules tested and deployed.",
        ),
        IntegrationItem(
            id = "voice_local",
            name = "On-Device Speech & TTS",
            category = "Voice & Avatar",
            state = IntegrationState.LOCAL_ONLY,
            detail = "Android SpeechRecognizer + natural female TTS with local portrait animation.",
            requiredSetup = "External neural lip-sync endpoint awaiting configuration for full facial micro-expressions.",
        ),
        IntegrationItem(
            id = "image_gen",
            name = "Gemini Image Generation",
            category = "Create Studio",
            state = IntegrationState.BLAZE_REQUIRED,
            detail = "Uses gemini-nano-banana-2.1 directly via Firebase AI Logic.",
            requiredSetup = "Requires Firebase Blaze pay-as-you-go plan. Daily quota defaults to 5 images/day.",
        ),
        IntegrationItem(
            id = "home_assistant",
            name = "Home Assistant & MQTT",
            category = "Physical World",
            state = IntegrationState.AWAITING_CREDENTIALS,
            detail = "Relay control, lighting, sensors, Zigbee/Z-Wave/Thread hubs.",
            requiredSetup = "Requires Home Assistant base URL and long-lived access token on a secure backend.",
        ),
        IntegrationItem(
            id = "esp32_xiaozhi",
            name = "ESP32-S3 + INMP441 (XiaoZhi)",
            category = "Hardware",
            state = IntegrationState.AWAITING_HARDWARE,
            detail = "16 kHz Wi-Fi audio streaming and existing relay hardware bridge.",
            requiredSetup = "Pair physical ESP32-S3 board on the local network; relay firmware preserved.",
        ),
        IntegrationItem(
            id = "cloudflare_pages",
            name = "Cloudflare Pages Publishing",
            category = "Code & Websites",
            state = IntegrationState.AWAITING_CREDENTIALS,
            detail = "Preview and production site deployments at /s/{site-slug}.",
            requiredSetup = "Requires server-side CLOUDFLARE_API_TOKEN and CLOUDFLARE_ACCOUNT_ID.",
        ),
        IntegrationItem(
            id = "video_gpu",
            name = "Video Render Workers (Modal / ComfyUI)",
            category = "Video Rendering",
            state = IntegrationState.AWAITING_CREDENTIALS,
            detail = "Async background scene rendering for 9:16, 1:1, and 16:9 videos.",
            requiredSetup = "Requires deployed GPU worker endpoint credentials. Not free unlimited GPU.",
        ),
        IntegrationItem(
            id = "social_oauth",
            name = "Social Publishing (Meta / X / LinkedIn / Telegram)",
            category = "Business & Content",
            state = IntegrationState.AWAITING_CREDENTIALS,
            detail = "Unified inbox, scheduled publishing, and Ads Boost execution.",
            requiredSetup = "Requires official platform OAuth tokens. Profile URLs do not grant publishing rights.",
        ),
        IntegrationItem(
            id = "neural_lipsync",
            name = "Audio-Driven Neural Lip-Sync",
            category = "Avatar",
            state = IntegrationState.AWAITING_CREDENTIALS,
            detail = "Real-time neural facial micro-expressions and lip synchronization.",
            requiredSetup = "Requires external neural avatar server; currently using local portrait animation fallback.",
        ),
        IntegrationItem(
            id = "cctv_bridge",
            name = "Camera & CCTV Integration",
            category = "Physical World",
            state = IntegrationState.AWAITING_HARDWARE,
            detail = "Old-phone camera route identified as confirmed; IP/NVR streams unverified until paired.",
            requiredSetup = "Requires local RTSP/WebRTC converter with access control.",
        ),
    )
}
