package com.example.data

import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class NanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null) {
            check(uid == expectedUserId) { "Signed-in account changed; refusing cross-user operation." }
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun <T> Flow<T>.logFirestoreErrors(
        uid: String,
        operation: OperationType,
        path: String,
    ): Flow<T> = catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: (error as? Exception)
        if (root != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(root, operation, path)
        }
        throw error
    }

    // --- PROFILE ---
    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        email: String?,
        photoUrl: String?,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid)
            val snap = ref.get().await()
            val safeName = displayName.trim().ifBlank { "NanceGPT User" }.take(100)
            if (!snap.exists()) {
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to email?.take(160),
                    "photoUrl" to photoUrl?.take(500),
                    "selectedAvatarId" to AvatarCatalog.OFFICIAL_ID,
                    "voiceSpeechRate" to 1.0,
                    "voicePitch" to 1.0,
                    "preferredProvider" to "gemini-4-hydrogen",
                    "dailyImageQuota" to 5L,
                    "imagesUsedToday" to 0L,
                    "lastQuotaDate" to todayDateKey(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            } else {
                val existingDate = snap.getString("lastQuotaDate").orEmpty()
                if (existingDate != todayDateKey()) {
                    ref.update(
                        mapOf(
                            "imagesUsedToday" to 0L,
                            "lastQuotaDate" to todayDateKey(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    ).await()
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logFirestoreErrors(uid, OperationType.GET, path)
        )
    }

    suspend fun updateAvatarAndVoice(
        userId: String,
        selectedAvatarId: String,
        speechRate: Double,
        pitch: Double,
        preferredProvider: String,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeAvatar = if (selectedAvatarId in listOf(
                    AvatarCatalog.OFFICIAL_ID,
                    AvatarCatalog.ELENA_ID,
                    AvatarCatalog.MAYA_ID,
                    AvatarCatalog.PRIVATE_UPLOAD_ID,
                )
            ) selectedAvatarId else AvatarCatalog.OFFICIAL_ID
            userDoc(uid).update(
                mapOf(
                    "selectedAvatarId" to safeAvatar,
                    "voiceSpeechRate" to speechRate.coerceIn(0.6, 1.8),
                    "voicePitch" to pitch.coerceIn(0.6, 1.6),
                    "preferredProvider" to preferredProvider.take(60),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun incrementImageUsage(userId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid)
            val snap = ref.get().await()
            val lastDate = snap.getString("lastQuotaDate").orEmpty()
            val used = if (lastDate == todayDateKey()) (snap.getLong("imagesUsedToday") ?: 0L) else 0L
            ref.update(
                mapOf(
                    "imagesUsedToday" to (used + 1L).coerceAtMost(1000L),
                    "lastQuotaDate" to todayDateKey(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CONVERSATIONS & MESSAGES ---
    fun observeConversations(userId: String): Flow<List<Conversation>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/conversations"
        emitAll(
            userDoc(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Conversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    fun observeMessages(userId: String, conversationId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/conversations/$conversationId/messages"
        emitAll(
            userDoc(uid).collection("conversations").document(conversationId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ChatMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createConversation(
        userId: String,
        title: String,
        preview: String = "",
    ): Result<String> {
        val path = "users/$userId/conversations"
        return try {
            val uid = requireUserId(userId)
            val docRef = userDoc(uid).collection("conversations").document()
            val payload = mapOf(
                "userId" to uid,
                "title" to title.trim().ifBlank { "New Conversation" }.take(140),
                "lastMessagePreview" to preview.take(400),
                "messageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun renameConversation(userId: String, conversationId: String, newTitle: String): Result<Unit> {
        val path = "users/$userId/conversations/$conversationId"
        return try {
            val uid = requireUserId(userId)
            val clean = newTitle.trim().take(140)
            require(clean.isNotEmpty()) { "Title cannot be empty" }
            userDoc(uid).collection("conversations").document(conversationId).update(
                mapOf(
                    "title" to clean,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit> {
        val path = "users/$userId/conversations/$conversationId"
        return try {
            val uid = requireUserId(userId)
            val convRef = userDoc(uid).collection("conversations").document(conversationId)
            val msgs = convRef.collection("messages").get().await()
            val batch = db.batch()
            for (doc in msgs.documents) {
                batch.delete(doc.reference)
            }
            batch.delete(convRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        userId: String,
        conversationId: String,
        role: String,
        text: String,
        toolName: String? = null,
        toolStatus: String? = null,
        providerUsed: String? = null,
        memoryUsed: String? = null,
        hasAttachment: Boolean = false,
        attachmentLabel: String? = null,
        autoTitle: String? = null,
    ): Result<String> {
        val path = "users/$userId/conversations/$conversationId/messages"
        return try {
            val uid = requireUserId(userId)
            val safeRole = if (role in listOf("user", "model", "tool")) role else "model"
            val convRef = userDoc(uid).collection("conversations").document(conversationId)
            val msgRef = convRef.collection("messages").document()
            val msgPayload = mapOf<String, Any?>(
                "userId" to uid,
                "conversationId" to conversationId,
                "role" to safeRole,
                "text" to text.trim().ifBlank { "(empty)" }.take(16000),
                "toolName" to toolName?.take(80),
                "toolStatus" to toolStatus?.take(60),
                "providerUsed" to providerUsed?.take(80),
                "memoryUsed" to memoryUsed?.take(400),
                "hasAttachment" to hasAttachment,
                "attachmentLabel" to attachmentLabel?.take(200),
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            val convUpdate = mutableMapOf<String, Any>(
                "lastMessagePreview" to text.replace("\n", " ").trim().take(380),
                "messageCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!autoTitle.isNullOrBlank()) {
                convUpdate["title"] = autoTitle.trim().take(140)
            }
            if (!toolName.isNullOrBlank()) {
                convUpdate["activeTool"] = toolName.take(60)
            }

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(convRef, convUpdate)
            batch.commit().await()
            Result.success(msgRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- MEMORIES ---
    fun observeMemories(userId: String): Flow<List<MemoryEntry>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/memories"
        emitAll(
            userDoc(uid).collection("memories")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MemoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveMemory(userId: String, content: String, category: String, source: String): Result<Unit> {
        val path = "users/$userId/memories"
        return try {
            val uid = requireUserId(userId)
            val safeCategory = if (category in listOf("preference", "fact", "project", "pattern", "correction")) category else "preference"
            val cleanContent = content.trim().take(1000)
            require(cleanContent.isNotEmpty()) { "Memory content cannot be empty" }
            val ref = userDoc(uid).collection("memories").document()
            ref.set(
                mapOf(
                    "userId" to uid,
                    "content" to cleanContent,
                    "category" to safeCategory,
                    "source" to source.trim().ifBlank { "User" }.take(120),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(userId: String, memoryId: String): Result<Unit> {
        val path = "users/$userId/memories/$memoryId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).collection("memories").document(memoryId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- TASKS ---
    fun observeTasks(userId: String): Flow<List<AutomationTask>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/tasks"
        emitAll(
            userDoc(uid).collection("tasks")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AutomationTask::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createTask(
        userId: String,
        name: String,
        description: String,
        schedule: String,
        requiresApproval: Boolean,
    ): Result<Unit> {
        val path = "users/$userId/tasks"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(120)
            require(cleanName.isNotEmpty()) { "Task name required" }
            val status = if (requiresApproval) "awaiting_approval" else "active"
            userDoc(uid).collection("tasks").document().set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "description" to description.trim().take(1000),
                    "schedule" to schedule.trim().ifBlank { "Manual" }.take(120),
                    "status" to status,
                    "requiresApproval" to requiresApproval,
                    "lastRunNote" to "Awaiting configured background scheduler",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTaskStatus(userId: String, taskId: String, newStatus: String, note: String? = null): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId(userId)
            val safeStatus = if (newStatus in listOf("active", "paused", "awaiting_approval", "completed")) newStatus else "paused"
            val update = mutableMapOf<String, Any>(
                "status" to safeStatus,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (note != null) update["lastRunNote"] = note.take(500)
            userDoc(uid).collection("tasks").document(taskId).update(update).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTask(userId: String, taskId: String): Result<Unit> {
        val path = "users/$userId/tasks/$taskId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).collection("tasks").document(taskId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CLASSROOM LESSONS ---
    fun observeLessons(userId: String): Flow<List<ClassroomLesson>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/lessons"
        emitAll(
            userDoc(uid).collection("lessons")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ClassroomLesson::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun saveLesson(
        userId: String,
        topic: String,
        level: String,
        outline: String,
        boardContent: String,
        questionsSummary: String?,
        score: Long = 0L,
        totalQuestions: Long = 4L,
        status: String = "in_progress",
    ): Result<String> {
        val path = "users/$userId/lessons"
        return try {
            val uid = requireUserId(userId)
            val ref = userDoc(uid).collection("lessons").document()
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "topic" to topic.trim().ifBlank { "Untitled Lesson" }.take(160),
                "level" to level.trim().ifBlank { "Intermediate" }.take(60),
                "outline" to outline.take(4000),
                "boardContent" to boardContent.take(8000),
                "questionsSummary" to questionsSummary?.take(4000),
                "score" to score.coerceIn(0L, 100L),
                "totalQuestions" to totalQuestions.coerceIn(0L, 20L),
                "status" to if (status == "completed") "completed" else "in_progress",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun completeLesson(userId: String, lessonId: String, score: Long, totalQuestions: Long): Result<Unit> {
        val path = "users/$userId/lessons/$lessonId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).collection("lessons").document(lessonId).update(
                mapOf(
                    "score" to score.coerceIn(0L, 100L),
                    "totalQuestions" to totalQuestions.coerceIn(0L, 20L),
                    "status" to "completed",
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- CREATIVE JOBS ---
    fun observeCreativeJobs(userId: String): Flow<List<CreativeJob>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/creative_jobs"
        emitAll(
            userDoc(uid).collection("creative_jobs")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CreativeJob::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun createCreativeJob(
        userId: String,
        jobType: String,
        prompt: String,
        style: String?,
        aspectRatio: String?,
        provider: String,
        status: String = "queued",
        outputSummary: String? = null,
        errorMessage: String? = null,
    ): Result<String> {
        val path = "users/$userId/creative_jobs"
        return try {
            val uid = requireUserId(userId)
            val safeType = if (jobType in listOf("image", "video", "flyer", "resume", "document", "content_plan")) jobType else "document"
            val safeStatus = if (status in listOf("queued", "processing", "completed", "failed", "cancelled")) status else "queued"
            val ref = userDoc(uid).collection("creative_jobs").document()
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "jobType" to safeType,
                "prompt" to prompt.trim().ifBlank { "Untitled prompt" }.take(2000),
                "style" to style?.take(80),
                "aspectRatio" to aspectRatio?.take(20),
                "status" to safeStatus,
                "provider" to provider.take(80),
                "outputSummary" to outputSummary?.take(8000),
                "errorMessage" to errorMessage?.take(1000),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCreativeJob(
        userId: String,
        jobId: String,
        status: String,
        outputSummary: String? = null,
        errorMessage: String? = null,
    ): Result<Unit> {
        val path = "users/$userId/creative_jobs/$jobId"
        return try {
            val uid = requireUserId(userId)
            val update = mutableMapOf<String, Any>(
                "status" to status,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (outputSummary != null) update["outputSummary"] = outputSummary.take(8000)
            if (errorMessage != null) update["errorMessage"] = errorMessage.take(1000)
            userDoc(uid).collection("creative_jobs").document(jobId).update(update).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- DEVICES ---
    fun observeDevices(userId: String): Flow<List<ConnectedDevice>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/devices"
        emitAll(
            userDoc(uid).collection("devices")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ConnectedDevice::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun addDevice(
        userId: String,
        name: String,
        room: String,
        protocol: String,
        endpointStatus: String,
        notes: String?,
    ): Result<Unit> {
        val path = "users/$userId/devices"
        return try {
            val uid = requireUserId(userId)
            val safeProto = if (protocol in listOf("home_assistant", "esp32_s3", "mqtt", "bluetooth", "camera")) protocol else "home_assistant"
            val safeStatus = if (endpointStatus in listOf("awaiting_credentials", "awaiting_hardware", "offline", "connected")) endpointStatus else "awaiting_credentials"
            val payload = mapOf<String, Any?>(
                "userId" to uid,
                "name" to name.trim().ifBlank { "Unnamed Device" }.take(100),
                "room" to room.trim().ifBlank { "Home" }.take(80),
                "protocol" to safeProto,
                "endpointStatus" to safeStatus,
                "notes" to notes?.take(600),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            userDoc(uid).collection("devices").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteDevice(userId: String, deviceId: String): Result<Unit> {
        val path = "users/$userId/devices/$deviceId"
        return try {
            val uid = requireUserId(userId)
            userDoc(uid).collection("devices").document(deviceId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- AUDIT LOGS ---
    fun observeAuditLogs(userId: String): Flow<List<AuditLog>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/audit_logs"
        emitAll(
            userDoc(uid).collection("audit_logs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AuditLog::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                    )
                }
                .logFirestoreErrors(uid, OperationType.LIST, path)
        )
    }

    suspend fun logAudit(
        userId: String,
        action: String,
        toolName: String,
        outcome: String,
        details: String,
    ): Result<Unit> {
        val path = "users/$userId/audit_logs"
        return try {
            val uid = requireUserId(userId)
            val safeOutcome = if (outcome in listOf("success", "awaiting_credentials", "denied", "error", "cancelled")) outcome else "error"
            userDoc(uid).collection("audit_logs").document().set(
                mapOf(
                    "userId" to uid,
                    "action" to action.take(120),
                    "toolName" to toolName.take(80),
                    "outcome" to safeOutcome,
                    "details" to details.take(1000),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }
}
