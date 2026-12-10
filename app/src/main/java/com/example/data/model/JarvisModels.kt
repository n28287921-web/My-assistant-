package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class JarvisLanguage(val label: String, val bcp47: String) {
    BILINGUAL("Hindi + English", "hi-IN"),
    HI("हिन्दी (Hindi)", "hi-IN"),
    EN("English", "en-IN");

    companion object {
        fun safeValueOf(raw: String?): JarvisLanguage =
            entries.firstOrNull { it.name == raw } ?: BILINGUAL
    }
}

enum class MemoryCategory(val displayName: String) {
    PREFERENCE("Preference"),
    FACT("Personal Fact"),
    ROUTINE("Daily Routine"),
    LANGUAGE("Language Style"),
    CONTACT("VIP Contact");

    companion object {
        fun safeValueOf(raw: String?): MemoryCategory =
            entries.firstOrNull { it.name == raw } ?: PREFERENCE
    }
}

enum class ToolCategory(val displayName: String, val sensitiveByDefault: Boolean) {
    APP_LAUNCH("App Launcher", false),
    WHATSAPP("WhatsApp Draft", true),
    CALL("Phone Dialer", true),
    CAMERA("Camera Capture", false),
    YOUTUBE("YouTube Control", false),
    WEB_SEARCH("Web Search", false),
    SAMSUNG_ROUTINE("Samsung Routines", false),
    VOICE_ACCESS("Voice Access", false),
    CUSTOM_WORKFLOW("Custom Workflow", true);

    companion object {
        fun safeValueOf(raw: String?): ToolCategory =
            entries.firstOrNull { it.name == raw } ?: CUSTOM_WORKFLOW
    }
}

enum class TaskStatus(val label: String) {
    EXECUTED("Executed"),
    CONFIRMED("Confirmed"),
    CANCELLED("Cancelled"),
    FAILED("Failed"),
    PENDING_CONFIRMATION("Pending Confirmation");

    companion object {
        fun safeValueOf(raw: String?): TaskStatus =
            entries.firstOrNull { it.name == raw } ?: EXECUTED
    }
}

enum class ChatRole {
    USER,
    ASSISTANT,
    SYSTEM;

    companion object {
        fun safeValueOf(raw: String?): ChatRole =
            entries.firstOrNull { it.name == raw } ?: ASSISTANT
    }
}

@Keep
@IgnoreExtraProperties
data class AiMemory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = MemoryCategory.PREFERENCE.name,
    val content: String = "",
    val language: String = JarvisLanguage.BILINGUAL.name,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class JarvisTool(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val category: String = ToolCategory.CUSTOM_WORKFLOW.name,
    val actionPayload: String = "",
    val requiresConfirmation: Boolean = true,
    val enabled: Boolean = true,
    val builtIn: Boolean = false,
    val usageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationWorkflow(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val triggerPhrase: String = "",
    val steps: List<String> = emptyList(),
    val enabled: Boolean = true,
    val requiresConfirmation: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AutomationTaskLog(
    @DocumentId val id: String = "",
    val userId: String = "",
    val toolName: String = "",
    val commandText: String = "",
    val status: String = TaskStatus.EXECUTED.name,
    val resultSummary: String = "",
    val language: String = JarvisLanguage.BILINGUAL.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatMessageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = ChatRole.USER.name,
    val text: String = "",
    val language: String = JarvisLanguage.BILINGUAL.name,
    val actionTool: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)
