package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.model.AiMemory
import com.example.data.model.AutomationTaskLog
import com.example.data.model.AutomationWorkflow
import com.example.data.model.ChatMessageRecord
import com.example.data.model.ChatRole
import com.example.data.model.JarvisLanguage
import com.example.data.model.JarvisTool
import com.example.data.model.MemoryCategory
import com.example.data.model.TaskStatus
import com.example.data.model.ToolCategory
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

class JarvisRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    private fun <T> observeSubcollection(
        userId: String,
        collectionName: String,
        orderField: String = "createdAt",
        direction: Query.Direction = Query.Direction.DESCENDING,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch for $collectionName observation." }
        val path = "users/$uid/$collectionName"
        emitAll(
            userDoc(uid).collection(collectionName)
                .orderBy(orderField, direction)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMemories(userId: String): Flow<List<AiMemory>> =
        observeSubcollection(userId, "memories", "createdAt", Query.Direction.DESCENDING, AiMemory::class.java)

    fun observeTools(userId: String): Flow<List<JarvisTool>> =
        observeSubcollection(userId, "tools", "createdAt", Query.Direction.ASCENDING, JarvisTool::class.java)

    fun observeWorkflows(userId: String): Flow<List<AutomationWorkflow>> =
        observeSubcollection(userId, "workflows", "createdAt", Query.Direction.DESCENDING, AutomationWorkflow::class.java)

    fun observeTaskHistory(userId: String): Flow<List<AutomationTaskLog>> =
        observeSubcollection(userId, "task_history", "createdAt", Query.Direction.DESCENDING, AutomationTaskLog::class.java)

    fun observeChatMessages(userId: String): Flow<List<ChatMessageRecord>> =
        observeSubcollection(userId, "chat_messages", "createdAt", Query.Direction.ASCENDING, ChatMessageRecord::class.java)

    suspend fun seedDefaultToolsIfEmpty(userId: String): Result<Unit> {
        val path = "users/$userId/tools"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val toolsCol = userDoc(uid).collection("tools")
            val existing = toolsCol.limit(1).get().await()
            if (!existing.isEmpty) return Result.success(Unit)

            val defaults = listOf(
                Triple("tool_app_launcher", ToolCategory.APP_LAUNCH, false) to Pair(
                    "App Launcher",
                    "Open installed Android apps such as Chrome, Settings, Gallery, Maps, or Spotify."
                ),
                Triple("tool_whatsapp_draft", ToolCategory.WHATSAPP, true) to Pair(
                    "WhatsApp Drafter",
                    "Prepare WhatsApp messages in Hindi or English and ask confirmation before opening WhatsApp."
                ),
                Triple("tool_phone_dialer", ToolCategory.CALL, true) to Pair(
                    "Phone Dialer",
                    "Dial phone numbers or contacts safely with mandatory confirmation before placing a call."
                ),
                Triple("tool_camera_capture", ToolCategory.CAMERA, false) to Pair(
                    "Camera Capture",
                    "Launch the Samsung camera or capture a quick photo directly."
                ),
                Triple("tool_youtube_search", ToolCategory.YOUTUBE, false) to Pair(
                    "YouTube Voice Search",
                    "Search and open videos or music directly in YouTube."
                ),
                Triple("tool_web_search", ToolCategory.WEB_SEARCH, false) to Pair(
                    "Internet Search",
                    "Search live topics on Google via Android Chrome."
                ),
                Triple("tool_samsung_routines", ToolCategory.SAMSUNG_ROUTINE, false) to Pair(
                    "Samsung Modes & Routines",
                    "Open Samsung Modes and Routines / Bixby Routines automation triggers."
                ),
                Triple("tool_voice_access", ToolCategory.VOICE_ACCESS, false) to Pair(
                    "Voice Access & Accessibility",
                    "Enable or launch Android Voice Access and JARVIS Accessibility Service bridge."
                )
            )

            val batch = db.batch()
            defaults.forEach { (meta, copy) ->
                val (docId, category, confirm) = meta
                val (name, desc) = copy
                val docRef = toolsCol.document(docId)
                val payload = mapOf(
                    "userId" to uid,
                    "name" to name,
                    "description" to desc,
                    "category" to category.name,
                    "actionPayload" to when (category) {
                        ToolCategory.WHATSAPP -> "com.whatsapp"
                        ToolCategory.YOUTUBE -> "com.google.android.youtube"
                        ToolCategory.SAMSUNG_ROUTINE -> "com.samsung.android.app.routines"
                        ToolCategory.VOICE_ACCESS -> "com.google.android.apps.accessibility.voiceaccess"
                        else -> ""
                    },
                    "requiresConfirmation" to confirm,
                    "enabled" to true,
                    "builtIn" to true,
                    "usageCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun addMemory(
        content: String,
        category: MemoryCategory,
        language: JarvisLanguage
    ): Result<Unit> {
        val trimmed = content.trim().take(500)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories"
        return try {
            require(trimmed.isNotBlank()) { "Memory content cannot be empty." }
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("memories").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "category" to category.name,
                "content" to trimmed,
                "language" to language.name,
                "enabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleMemory(memoryId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            require(memoryId.isNotBlank())
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("memories").document(memoryId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMemory(memoryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories/$memoryId"
        return try {
            require(memoryId.isNotBlank())
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("memories").document(memoryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearAllMemories(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/memories"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("memories")
            path = col.path
            val docs = col.get().await()
            if (!docs.isEmpty) {
                val batch = db.batch()
                docs.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun addTool(
        name: String,
        description: String,
        category: ToolCategory,
        actionPayload: String,
        requiresConfirmation: Boolean
    ): Result<Unit> {
        val cleanName = name.trim().take(80)
        val cleanDesc = description.trim().take(300)
        val cleanPayload = actionPayload.trim().take(500)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tools"
        return try {
            require(cleanName.isNotBlank()) { "Tool name cannot be blank." }
            require(cleanDesc.isNotBlank()) { "Tool description cannot be blank." }
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("tools").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "description" to cleanDesc,
                "category" to category.name,
                "actionPayload" to cleanPayload,
                "requiresConfirmation" to requiresConfirmation,
                "enabled" to true,
                "builtIn" to false,
                "usageCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleTool(toolId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tools/$toolId"
        return try {
            require(toolId.isNotBlank())
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("tools").document(toolId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateToolConfirmation(toolId: String, requiresConfirmation: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tools/$toolId"
        return try {
            require(toolId.isNotBlank())
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("tools").document(toolId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "requiresConfirmation" to requiresConfirmation,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun incrementToolUsage(toolId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tools/$toolId"
        return try {
            require(toolId.isNotBlank())
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("tools").document(toolId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "usageCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTool(toolId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/tools/$toolId"
        return try {
            require(toolId.isNotBlank())
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("tools").document(toolId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addWorkflow(
        title: String,
        triggerPhrase: String,
        steps: List<String>,
        requiresConfirmation: Boolean
    ): Result<Unit> {
        val cleanTitle = title.trim().take(100)
        val cleanTrigger = triggerPhrase.trim().take(120)
        val cleanSteps = steps.map { it.trim() }.filter { it.isNotBlank() }.take(10)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workflows"
        return try {
            require(cleanTitle.isNotBlank()) { "Workflow title cannot be empty." }
            require(cleanTrigger.isNotBlank()) { "Trigger phrase cannot be empty." }
            require(cleanSteps.isNotEmpty()) { "Workflow needs at least one step." }
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("workflows").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "title" to cleanTitle,
                "triggerPhrase" to cleanTrigger,
                "steps" to cleanSteps,
                "enabled" to true,
                "requiresConfirmation" to requiresConfirmation,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleWorkflow(workflowId: String, enabled: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workflows/$workflowId"
        return try {
            require(workflowId.isNotBlank())
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("workflows").document(workflowId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "enabled" to enabled,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteWorkflow(workflowId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workflows/$workflowId"
        return try {
            require(workflowId.isNotBlank())
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("workflows").document(workflowId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logTask(
        toolName: String,
        commandText: String,
        status: TaskStatus,
        resultSummary: String,
        language: JarvisLanguage
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/task_history"
        return try {
            val cleanTool = toolName.trim().take(80).ifBlank { "JARVIS Core" }
            val cleanCommand = commandText.trim().take(500).ifBlank { "Voice command" }
            val cleanSummary = resultSummary.trim().take(500)
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("task_history").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "toolName" to cleanTool,
                "commandText" to cleanCommand,
                "status" to status.name,
                "resultSummary" to cleanSummary,
                "language" to language.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateTaskStatus(
        taskId: String,
        newStatus: TaskStatus,
        resultSummary: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/task_history/$taskId"
        return try {
            require(taskId.isNotBlank())
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("task_history").document(taskId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to newStatus.name,
                    "resultSummary" to resultSummary.trim().take(500),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addChatMessage(
        role: ChatRole,
        text: String,
        language: JarvisLanguage,
        actionTool: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chat_messages"
        return try {
            val cleanText = text.trim().take(4000)
            require(cleanText.isNotBlank()) { "Message cannot be blank." }
            val cleanTool = actionTool?.trim()?.take(80)?.takeIf { it.isNotBlank() }
            val uid = requireUserId()
            val docRef = userDoc(uid).collection("chat_messages").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "role" to role.name,
                "text" to cleanText,
                "language" to language.name,
                "actionTool" to cleanTool,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun clearChatHistory(): Result<Unit> {
        var path = "users/${auth.currentUser?.uid ?: "unauthenticated"}/chat_messages"
        return try {
            val uid = requireUserId()
            val col = userDoc(uid).collection("chat_messages")
            path = col.path
            val docs = col.get().await()
            if (!docs.isEmpty) {
                val batch = db.batch()
                docs.documents.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
