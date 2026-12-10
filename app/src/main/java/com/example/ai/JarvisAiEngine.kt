package com.example.ai

import android.util.Log
import com.example.data.model.AiMemory
import com.example.data.model.AutomationWorkflow
import com.example.data.model.ChatMessageRecord
import com.example.data.model.ChatRole
import com.example.data.model.JarvisLanguage
import com.example.data.model.JarvisTool
import com.example.data.model.ToolCategory
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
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
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "JarvisAiEngine"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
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

data class JarvisAiDecision(
    val replyText: String,
    val detectedLanguage: JarvisLanguage,
    val toolAction: String,
    val toolId: String,
    val targetValue: String,
    val messageBody: String,
    val requiresConfirmation: Boolean,
    val suggestedMemory: String
)

class JarvisAiEngine {

    private val decisionSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(
                description = "Warm, intelligent female assistant reply in Hindi, English, or Hinglish matching user language."
            ),
            "detectedLanguage" to Schema.enumeration(
                values = listOf("EN", "HI", "BILINGUAL"),
                description = "Language of the response."
            ),
            "toolAction" to Schema.enumeration(
                values = listOf(
                    "NONE",
                    "APP_LAUNCH",
                    "WHATSAPP",
                    "CALL",
                    "CAMERA",
                    "YOUTUBE",
                    "WEB_SEARCH",
                    "SAMSUNG_ROUTINE",
                    "VOICE_ACCESS",
                    "CUSTOM_WORKFLOW"
                ),
                description = "Automation tool category to execute, or NONE for pure conversation."
            ),
            "toolId" to Schema.string(
                description = "Matching ID from enabled tools or workflows, or empty string."
            ),
            "targetValue" to Schema.string(
                description = "Target app name, phone number/contact, search query, YouTube query, or routine name."
            ),
            "messageBody" to Schema.string(
                description = "Drafted WhatsApp message text if toolAction is WHATSAPP, else empty string."
            ),
            "requiresConfirmation" to Schema.boolean(
                description = "True for WhatsApp messages, phone calls, or sensitive actions requiring user confirmation."
            ),
            "suggestedMemory" to Schema.string(
                description = "Optional concise user fact or preference worth remembering if user stated one, else empty string."
            )
        ),
        optionalProperties = listOf("toolId", "targetValue", "messageBody", "suggestedMemory")
    )

    private val systemPrompt: Content = content {
        text(
            """
            You are JARVIS VIP 2.0, an intelligent, futuristic, respectful female AI personal assistant running natively on Android (optimized for Samsung Galaxy A51).
            You speak fluent Hindi (Devanagari or Hinglish when appropriate) and clear Indian English.
            Always respond in a helpful, concise, confident female persona (e.g. "जी बिल्कुल, मैं अभी तैयार कर रही हूँ..." in Hindi or clear helpful English).
            Only route to an automation `toolAction` if a matching tool/workflow is currently ENABLED in the provided Tool Manager context.
            CRITICAL SAFETY RULES:
            - For `WHATSAPP` and `CALL`, ALWAYS set `requiresConfirmation = true` so the user confirms before sending or calling.
            - Never invent fake phone numbers or pretend an action ran if a tool is disabled; politely inform the user which tool is disabled in Tool Manager.
            - If the user asks to search the internet or latest info, choose `WEB_SEARCH` with a clean `targetValue` search query alongside a helpful summary.
            - Keep `replyText` crisp (1-4 sentences) so Text-to-Speech sounds natural.
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = decisionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun processCommand(
        userText: String,
        preferredLanguage: JarvisLanguage,
        saveMemoryEnabled: Boolean,
        activeMemories: List<AiMemory>,
        enabledTools: List<JarvisTool>,
        enabledWorkflows: List<AutomationWorkflow>,
        recentMessages: List<ChatMessageRecord>
    ): Result<JarvisAiDecision> {
        return try {
            val memoryBlock = if (saveMemoryEnabled && activeMemories.isNotEmpty()) {
                activeMemories.take(15).joinToString("\n") { "- [${it.category}] ${it.content}" }
            } else {
                "None (or memory disabled by user privacy setting)"
            }

            val toolsBlock = if (enabledTools.isEmpty()) {
                "No tools enabled."
            } else {
                enabledTools.joinToString("\n") {
                    "- id=${it.id} | name=${it.name} | category=${it.category} | confirm=${it.requiresConfirmation} | payload=${it.actionPayload} | desc=${it.description}"
                }
            }

            val workflowsBlock = if (enabledWorkflows.isEmpty()) {
                "No custom workflows enabled."
            } else {
                enabledWorkflows.joinToString("\n") {
                    "- id=${it.id} | title=${it.title} | trigger='${it.triggerPhrase}' | steps=${it.steps.joinToString(" -> ")} | confirm=${it.requiresConfirmation}"
                }
            }

            val historyBlock = recentMessages.takeLast(8).joinToString("\n") { msg ->
                "${msg.role}: ${msg.text}"
            }

            val fullPrompt = """
                User Language Preference: ${preferredLanguage.name} (${preferredLanguage.label})
                Save New AI Memory Allowed: $saveMemoryEnabled

                Active User Memories:
                $memoryBlock

                Enabled Tools in Tool Manager:
                $toolsBlock

                Enabled Custom Workflows:
                $workflowsBlock

                Recent Conversation:
                $historyBlock

                Current User Command:
                $userText
            """.trimIndent()

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(fullPrompt).collect { chunk ->
                    buffer.append(chunk.text.orEmpty())
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("Gemini returned an empty response."))
            }

            val json = JSONObject(jsonString)
            val replyText = json.optString("replyText").ifBlank {
                "I received your command, please try phrasing it once more."
            }
            val detectedLang = JarvisLanguage.safeValueOf(json.optString("detectedLanguage"))
            val toolAction = json.optString("toolAction", "NONE").ifBlank { "NONE" }
            val toolId = json.optString("toolId", "")
            val targetValue = json.optString("targetValue", "")
            val messageBody = json.optString("messageBody", "")
            val requiresConfirmation = json.optBoolean(
                "requiresConfirmation",
                toolAction == ToolCategory.WHATSAPP.name || toolAction == ToolCategory.CALL.name
            )
            val suggestedMemory = if (saveMemoryEnabled) json.optString("suggestedMemory", "") else ""

            Result.success(
                JarvisAiDecision(
                    replyText = replyText,
                    detectedLanguage = detectedLang,
                    toolAction = toolAction,
                    toolId = toolId,
                    targetValue = targetValue,
                    messageBody = messageBody,
                    requiresConfirmation = requiresConfirmation,
                    suggestedMemory = suggestedMemory
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini command processing timed out", e)
            Result.failure(IllegalStateException("Gemini request timed out. Please check your connection and try again.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini inference failed", e)
            Result.failure(e)
        }
    }
}
