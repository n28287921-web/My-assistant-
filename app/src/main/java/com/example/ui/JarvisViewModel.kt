package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.JarvisAiEngine
import com.example.automation.AndroidAutomationExecutor
import com.example.automation.InstalledAppInfo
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
import com.example.data.preferences.JarvisPreferencesStore
import com.example.data.preferences.JarvisSettings
import com.example.data.repository.JarvisRepository
import com.example.voice.JarvisVoiceManager
import com.example.voice.VoiceListeningMode
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface DataUiState<out T> {
    data object Loading : DataUiState<Nothing>
    data class Success<T>(val data: T) : DataUiState<T>
    data class Error(val message: String) : DataUiState<Nothing>
}

data class PendingActionConfirmation(
    val taskId: String?,
    val toolId: String?,
    val toolName: String,
    val category: ToolCategory,
    val targetValue: String,
    val messageBody: String,
    val commandText: String,
    val language: JarvisLanguage
)

class JarvisViewModel(
    private val repository: JarvisRepository,
    private val aiEngine: JarvisAiEngine,
    private val preferencesStore: JarvisPreferencesStore,
    private val voiceManager: JarvisVoiceManager,
    private val automationExecutor: AndroidAutomationExecutor,
    private val currentUserId: String
) : ViewModel() {

    private fun <T> Flow<List<T>>.toUiStateFlow(label: String): StateFlow<DataUiState<List<T>>> =
        this.map<List<T>, DataUiState<List<T>>> { DataUiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(DataUiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = DataUiState.Loading
            )

    val settings: StateFlow<JarvisSettings> = preferencesStore.settingsFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = JarvisSettings()
        )

    val memoriesState: StateFlow<DataUiState<List<AiMemory>>> =
        repository.observeMemories(currentUserId).toUiStateFlow("memories")

    val toolsState: StateFlow<DataUiState<List<JarvisTool>>> =
        repository.observeTools(currentUserId).toUiStateFlow("tools")

    val workflowsState: StateFlow<DataUiState<List<AutomationWorkflow>>> =
        repository.observeWorkflows(currentUserId).toUiStateFlow("workflows")

    val taskHistoryState: StateFlow<DataUiState<List<AutomationTaskLog>>> =
        repository.observeTaskHistory(currentUserId).toUiStateFlow("task history")

    val chatMessagesState: StateFlow<DataUiState<List<ChatMessageRecord>>> =
        repository.observeChatMessages(currentUserId).toUiStateFlow("chat messages")

    val listeningMode: StateFlow<VoiceListeningMode> = voiceManager.listeningMode
    val isSpeaking: StateFlow<Boolean> = voiceManager.isSpeaking
    val partialTranscript: StateFlow<String> = voiceManager.partialTranscript
    val voiceStatus: StateFlow<String> = voiceManager.voiceStatus

    private val _isThinking = MutableStateFlow(false)
    val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _pendingConfirmation = MutableStateFlow<PendingActionConfirmation?>(null)
    val pendingConfirmation: StateFlow<PendingActionConfirmation?> = _pendingConfirmation.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    init {
        viewModelScope.launch {
            repository.seedDefaultToolsIfEmpty(currentUserId)
        }
        viewModelScope.launch {
            settings.collect { cfg ->
                voiceManager.updateVoiceConfig(cfg.language, cfg.femaleVoiceEnabled)
            }
        }
        refreshInstalledApps()
    }

    fun refreshInstalledApps() {
        _installedApps.value = automationExecutor.listLaunchableApps()
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun sendCommand(rawInput: String) {
        val text = rawInput.trim()
        if (text.isBlank() || _isThinking.value) return

        val currentSettings = settings.value
        val activeMemories = (memoriesState.value as? DataUiState.Success)?.data
            ?.filter { it.enabled }.orEmpty()
        val enabledTools = (toolsState.value as? DataUiState.Success)?.data
            ?.filter { it.enabled }.orEmpty()
        val enabledWorkflows = (workflowsState.value as? DataUiState.Success)?.data
            ?.filter { it.enabled }.orEmpty()
        val recentChat = (chatMessagesState.value as? DataUiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            _isThinking.value = true
            _bannerMessage.value = null
            try {
                repository.addChatMessage(
                    role = ChatRole.USER,
                    text = text,
                    language = currentSettings.language
                )

                val aiResult = aiEngine.processCommand(
                    userText = text,
                    preferredLanguage = currentSettings.language,
                    saveMemoryEnabled = currentSettings.saveAiMemory,
                    activeMemories = activeMemories,
                    enabledTools = enabledTools,
                    enabledWorkflows = enabledWorkflows,
                    recentMessages = recentChat
                )

                aiResult.onSuccess { decision ->
                    val actionLabel = decision.toolAction.takeIf { it != "NONE" }
                    repository.addChatMessage(
                        role = ChatRole.ASSISTANT,
                        text = decision.replyText,
                        language = decision.detectedLanguage,
                        actionTool = actionLabel
                    )

                    if (currentSettings.autoSpeakReplies) {
                        voiceManager.speak(decision.replyText, decision.detectedLanguage)
                    }

                    if (currentSettings.saveAiMemory && decision.suggestedMemory.isNotBlank()) {
                        repository.addMemory(
                            content = decision.suggestedMemory,
                            category = MemoryCategory.FACT,
                            language = decision.detectedLanguage
                        )
                    }

                    if (decision.toolAction != "NONE") {
                        handleToolDecision(
                            commandText = text,
                            actionName = decision.toolAction,
                            toolId = decision.toolId,
                            targetValue = decision.targetValue,
                            messageBody = decision.messageBody,
                            aiRequiresConfirm = decision.requiresConfirmation,
                            language = decision.detectedLanguage,
                            enabledTools = enabledTools,
                            globalConfirmSensitive = currentSettings.confirmSensitiveActions
                        )
                    }
                }.onFailure { err ->
                    val errMsg = err.localizedMessage ?: "Gemini AI encountered an error."
                    _bannerMessage.value = errMsg
                    repository.addChatMessage(
                        role = ChatRole.SYSTEM,
                        text = "AI Error: $errMsg",
                        language = currentSettings.language
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed processing command", e)
                _bannerMessage.value = e.localizedMessage ?: "Command failed."
            } finally {
                _isThinking.value = false
            }
        }
    }

    private suspend fun handleToolDecision(
        commandText: String,
        actionName: String,
        toolId: String,
        targetValue: String,
        messageBody: String,
        aiRequiresConfirm: Boolean,
        language: JarvisLanguage,
        enabledTools: List<JarvisTool>,
        globalConfirmSensitive: Boolean
    ) {
        val category = ToolCategory.safeValueOf(actionName)
        val matchedTool = enabledTools.firstOrNull { it.id == toolId }
            ?: enabledTools.firstOrNull { it.category == category.name }

        if (matchedTool == null && enabledTools.isNotEmpty()) {
            val disabledNote = "Tool '${category.displayName}' is disabled in Tool Manager."
            _bannerMessage.value = disabledNote
            repository.logTask(
                toolName = category.displayName,
                commandText = commandText,
                status = TaskStatus.CANCELLED,
                resultSummary = disabledNote,
                language = language
            )
            return
        }

        val toolDisplayName = matchedTool?.name ?: category.displayName
        val mustConfirm = aiRequiresConfirm ||
            (matchedTool?.requiresConfirmation == true) ||
            (globalConfirmSensitive && category.sensitiveByDefault)

        if (mustConfirm) {
            val taskId = repository.logTask(
                toolName = toolDisplayName,
                commandText = commandText,
                status = TaskStatus.PENDING_CONFIRMATION,
                resultSummary = "Awaiting user confirmation",
                language = language
            ).getOrNull()

            _pendingConfirmation.value = PendingActionConfirmation(
                taskId = taskId,
                toolId = matchedTool?.id,
                toolName = toolDisplayName,
                category = category,
                targetValue = targetValue.ifBlank { matchedTool?.actionPayload.orEmpty() },
                messageBody = messageBody,
                commandText = commandText,
                language = language
            )
        } else {
            val execResult = automationExecutor.executeAction(
                category = category,
                targetValue = targetValue,
                messageBody = messageBody,
                payloadOverride = matchedTool?.actionPayload.orEmpty()
            )
            if (execResult.success && matchedTool != null) {
                repository.incrementToolUsage(matchedTool.id)
            }
            repository.logTask(
                toolName = toolDisplayName,
                commandText = commandText,
                status = if (execResult.success) TaskStatus.EXECUTED else TaskStatus.FAILED,
                resultSummary = execResult.summary,
                language = language
            )
            _bannerMessage.value = execResult.summary
        }
    }

    fun confirmPendingAction(editedTarget: String, editedMessage: String) {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            val exec = automationExecutor.executeAction(
                category = pending.category,
                targetValue = editedTarget,
                messageBody = editedMessage
            )
            if (exec.success && !pending.toolId.isNullOrBlank()) {
                repository.incrementToolUsage(pending.toolId)
            }
            val finalStatus = if (exec.success) TaskStatus.CONFIRMED else TaskStatus.FAILED
            if (!pending.taskId.isNullOrBlank()) {
                repository.updateTaskStatus(pending.taskId, finalStatus, exec.summary)
            } else {
                repository.logTask(
                    toolName = pending.toolName,
                    commandText = pending.commandText,
                    status = finalStatus,
                    resultSummary = exec.summary,
                    language = pending.language
                )
            }
            _bannerMessage.value = exec.summary
        }
    }

    fun cancelPendingAction() {
        val pending = _pendingConfirmation.value ?: return
        _pendingConfirmation.value = null
        viewModelScope.launch {
            if (!pending.taskId.isNullOrBlank()) {
                repository.updateTaskStatus(
                    pending.taskId,
                    TaskStatus.CANCELLED,
                    "Cancelled by user safety gate."
                )
            }
            _bannerMessage.value = "${pending.toolName} cancelled."
        }
    }

    fun triggerDirectAutomation(
        category: ToolCategory,
        targetValue: String,
        messageBody: String = "",
        forceConfirmation: Boolean = category.sensitiveByDefault
    ) {
        val lang = settings.value.language
        if (forceConfirmation) {
            viewModelScope.launch {
                val taskId = repository.logTask(
                    toolName = category.displayName,
                    commandText = "Quick Action: ${category.displayName}",
                    status = TaskStatus.PENDING_CONFIRMATION,
                    resultSummary = "Awaiting user confirmation",
                    language = lang
                ).getOrNull()
                _pendingConfirmation.value = PendingActionConfirmation(
                    taskId = taskId,
                    toolId = null,
                    toolName = category.displayName,
                    category = category,
                    targetValue = targetValue,
                    messageBody = messageBody,
                    commandText = "Quick Action: ${category.displayName}",
                    language = lang
                )
            }
        } else {
            val res = automationExecutor.executeAction(category, targetValue, messageBody)
            viewModelScope.launch {
                repository.logTask(
                    toolName = category.displayName,
                    commandText = targetValue.ifBlank { category.displayName },
                    status = if (res.success) TaskStatus.EXECUTED else TaskStatus.FAILED,
                    resultSummary = res.summary,
                    language = lang
                )
            }
            _bannerMessage.value = res.summary
        }
    }

    // Voice & Wake Word controls
    fun startMicListening() {
        voiceManager.stopSpeaking()
        voiceManager.startCommandListening(
            language = settings.value.language,
            onResult = { recognized -> sendCommand(recognized) },
            onError = { err -> _bannerMessage.value = err }
        )
    }

    fun startWakeWordMode() {
        if (!settings.value.wakeWordEnabled) {
            _bannerMessage.value = "Enable 'Hey JARVIS' wake word in Privacy & Voice first."
            return
        }
        voiceManager.stopSpeaking()
        voiceManager.startWakeWordWatch(
            language = settings.value.language,
            onWakeCommand = { command -> sendCommand(command) },
            onError = { err -> _bannerMessage.value = err }
        )
    }

    fun stopVoiceListening() = voiceManager.stopListening()
    fun stopSpeaking() = voiceManager.stopSpeaking()

    // Tool Manager mutations
    fun addTool(
        name: String,
        description: String,
        category: ToolCategory,
        actionPayload: String,
        requiresConfirmation: Boolean
    ) {
        viewModelScope.launch {
            repository.addTool(name, description, category, actionPayload, requiresConfirmation)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun toggleTool(toolId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleTool(toolId, enabled)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun toggleToolConfirmation(toolId: String, requiresConfirmation: Boolean) {
        viewModelScope.launch {
            repository.updateToolConfirmation(toolId, requiresConfirmation)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun deleteTool(toolId: String) {
        viewModelScope.launch {
            repository.deleteTool(toolId)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun addWorkflow(
        title: String,
        triggerPhrase: String,
        steps: List<String>,
        requiresConfirmation: Boolean
    ) {
        viewModelScope.launch {
            repository.addWorkflow(title, triggerPhrase, steps, requiresConfirmation)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun toggleWorkflow(workflowId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleWorkflow(workflowId, enabled)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun deleteWorkflow(workflowId: String) {
        viewModelScope.launch {
            repository.deleteWorkflow(workflowId)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    // Memory & Privacy controls
    fun setLanguage(language: JarvisLanguage) {
        viewModelScope.launch { preferencesStore.setLanguage(language) }
    }

    fun setFemaleVoiceEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setFemaleVoiceEnabled(enabled) }
    }

    fun setAutoSpeakReplies(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setAutoSpeakReplies(enabled) }
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setWakeWordEnabled(enabled) }
    }

    fun setSaveAiMemory(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setSaveAiMemory(enabled) }
    }

    fun setConfirmSensitiveActions(enabled: Boolean) {
        viewModelScope.launch { preferencesStore.setConfirmSensitiveActions(enabled) }
    }

    fun addManualMemory(content: String, category: MemoryCategory) {
        viewModelScope.launch {
            repository.addMemory(content, category, settings.value.language)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun toggleMemory(memoryId: String, enabled: Boolean) {
        viewModelScope.launch {
            repository.toggleMemory(memoryId, enabled)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            repository.deleteMemory(memoryId)
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            repository.clearAllMemories()
                .onSuccess { _bannerMessage.value = "All saved AI memories cleared." }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            repository.clearChatHistory()
                .onSuccess { _bannerMessage.value = "Chat history cleared." }
                .onFailure { _bannerMessage.value = it.localizedMessage }
        }
    }

    fun openAccessibilitySettings() {
        val res = automationExecutor.openAccessibilitySettings()
        _bannerMessage.value = res.summary
    }

    fun openAppPermissionSettings() {
        val res = automationExecutor.openAppPermissionSettings()
        _bannerMessage.value = res.summary
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.release()
    }

    private companion object {
        const val TAG = "JarvisVM"
    }
}
