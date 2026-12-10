package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.model.ChatMessageRecord
import com.example.data.model.ChatRole
import com.example.data.model.JarvisLanguage
import com.example.data.model.ToolCategory
import com.example.data.preferences.JarvisSettings
import com.example.ui.DataUiState
import com.example.ui.components.AnimatedJarvisOrb
import com.example.ui.components.LanguagePillSelector
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonTeal
import com.example.voice.VoiceListeningMode

@Composable
fun AssistantScreen(
    settings: JarvisSettings,
    chatState: DataUiState<List<ChatMessageRecord>>,
    listeningMode: VoiceListeningMode,
    isSpeaking: Boolean,
    isThinking: Boolean,
    partialTranscript: String,
    voiceStatus: String,
    hasMicPermission: Boolean,
    onRequestMicPermission: () -> Unit,
    onTapSpeak: () -> Unit,
    onTapWakeWord: () -> Unit,
    onStopVoice: () -> Unit,
    onStopSpeaking: () -> Unit,
    onSendCommand: (String) -> Unit,
    onSelectLanguage: (JarvisLanguage) -> Unit,
    onQuickAction: (ToolCategory, String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()

    val messages = (chatState as? DataUiState.Success)?.data.orEmpty()
    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        // Voice HUD Card
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(22.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(22.dp))
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = if (isThinking) "GEMINI PROCESSING..." else voiceStatus.uppercase(),
                            style = MaterialTheme.typography.labelMedium,
                            color = if (listeningMode != VoiceListeningMode.IDLE) NeonTeal else CyanGlow
                        )
                        Text(
                            text = if (settings.femaleVoiceEnabled) "Female Voice • ${settings.language.label}" else settings.language.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    LanguagePillSelector(
                        selected = settings.language,
                        onSelect = onSelectLanguage
                    )
                }

                Spacer(Modifier.height(6.dp))

                AnimatedJarvisOrb(
                    listeningMode = listeningMode,
                    isSpeaking = isSpeaking,
                    isThinking = isThinking,
                    onTapOrb = {
                        if (!hasMicPermission) {
                            onRequestMicPermission()
                        } else if (listeningMode != VoiceListeningMode.IDLE) {
                            onStopVoice()
                        } else {
                            onTapSpeak()
                        }
                    }
                )

                if (partialTranscript.isNotBlank() && listeningMode != VoiceListeningMode.IDLE) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "\"$partialTranscript\"",
                        style = MaterialTheme.typography.bodyMedium,
                        color = CyanGlow
                    )
                }

                Spacer(Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (!hasMicPermission) onRequestMicPermission()
                            else if (listeningMode == VoiceListeningMode.ACTIVE_COMMAND) onStopVoice()
                            else onTapSpeak()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("speak_command_button")
                    ) {
                        Icon(
                            imageVector = if (listeningMode == VoiceListeningMode.ACTIVE_COMMAND) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = "Voice command",
                            tint = ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (listeningMode == VoiceListeningMode.ACTIVE_COMMAND) "Stop Mic" else "Speak",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (!hasMicPermission) onRequestMicPermission()
                            else if (listeningMode == VoiceListeningMode.WAKE_WORD_WATCH) onStopVoice()
                            else onTapWakeWord()
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("hey_jarvis_watch_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Hearing,
                            contentDescription = "Hey JARVIS wake watch",
                            tint = if (listeningMode == VoiceListeningMode.WAKE_WORD_WATCH) NeonTeal else ElectricCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (listeningMode == VoiceListeningMode.WAKE_WORD_WATCH) "Watching" else "Hey JARVIS",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    if (isSpeaking) {
                        OutlinedButton(
                            onClick = onStopSpeaking,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("stop_tts_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VolumeOff,
                                contentDescription = "Stop speaking",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Quick bilingual command chips
        LazyRow(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                AssistChip(
                    onClick = { onSendCommand("Namaste Jarvis, aaj ka briefing do aur weather search karo") },
                    label = { Text("Hindi Briefing") },
                    leadingIcon = { Icon(Icons.Rounded.AutoAwesome, null, Modifier.size(16.dp)) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                )
            }
            item {
                AssistChip(
                    onClick = { onQuickAction(ToolCategory.CAMERA, "", "") },
                    label = { Text("Open Camera") },
                    leadingIcon = { Icon(Icons.Rounded.CameraAlt, null, Modifier.size(16.dp)) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                )
            }
            item {
                AssistChip(
                    onClick = { onQuickAction(ToolCategory.YOUTUBE, "Latest tech news", "") },
                    label = { Text("YouTube Search") },
                    leadingIcon = { Icon(Icons.Rounded.PlayCircle, null, Modifier.size(16.dp)) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                )
            }
            item {
                AssistChip(
                    onClick = { onSendCommand("WhatsApp message draft karo Mom ke liye: Main ghar aa rahi hoon") },
                    label = { Text("WhatsApp Draft") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(16.dp)) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                )
            }
            item {
                AssistChip(
                    onClick = { onQuickAction(ToolCategory.WEB_SEARCH, "Samsung Galaxy A51 tips", "") },
                    label = { Text("Web Search") },
                    leadingIcon = { Icon(Icons.Rounded.Search, null, Modifier.size(16.dp)) },
                    colors = AssistChipDefaults.assistChipColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                )
            }
        }

        // Chat Feed
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (chatState) {
                is DataUiState.Loading -> {
                    CircularProgressIndicator(
                        modifier = Modifier.align(Alignment.Center),
                        color = ElectricCyan
                    )
                }
                is DataUiState.Error -> {
                    Text(
                        text = chatState.message,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.align(Alignment.Center).padding(16.dp)
                    )
                }
                is DataUiState.Success -> {
                    if (messages.isEmpty()) {
                        EmptyAssistantState(modifier = Modifier.align(Alignment.Center))
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(messages, key = { it.id.ifBlank { it.hashCode().toString() } }) { msg ->
                                ChatBubble(msg)
                            }
                        }
                    }
                }
            }
        }

        // Command Input Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = {
                    Text(
                        "Ask JARVIS in Hindi or English...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = ElectricCyan,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (inputText.isNotBlank() && !isThinking) {
                            onSendCommand(inputText)
                            inputText = ""
                        }
                    }
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_command_input")
            )

            FilledIconButton(
                onClick = {
                    if (inputText.isNotBlank() && !isThinking) {
                        onSendCommand(inputText)
                        inputText = ""
                    }
                },
                enabled = inputText.isNotBlank() && !isThinking,
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = ElectricCyan,
                    contentColor = DeepSpaceNavy
                ),
                modifier = Modifier
                    .size(52.dp)
                    .testTag("send_command_button")
            ) {
                if (isThinking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = DeepSpaceNavy,
                        strokeWidth = 2.dp
                    )
                } else {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = "Send command"
                    )
                }
            }
        }
    }
}

@Composable
private fun ChatBubble(message: ChatMessageRecord) {
    val role = ChatRole.safeValueOf(message.role)
    val isUser = role == ChatRole.USER
    val isSystem = role == ChatRole.SYSTEM

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            color = when {
                isUser -> MaterialTheme.colorScheme.primaryContainer
                isSystem -> MaterialTheme.colorScheme.errorContainer
                else -> MaterialTheme.colorScheme.surfaceVariant
            },
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp
            ),
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .border(
                    1.dp,
                    if (isUser) ElectricCyan.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outline,
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (isUser) 18.dp else 4.dp,
                        bottomEnd = if (isUser) 4.dp else 18.dp
                    )
                )
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = when (role) {
                            ChatRole.USER -> "YOU"
                            ChatRole.ASSISTANT -> "JARVIS VIP"
                            ChatRole.SYSTEM -> "SYSTEM"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isUser) CyanGlow else ElectricCyan
                    )
                    if (!message.actionTool.isNullOrBlank()) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(DeepSpaceNavy.copy(alpha = 0.7f))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = message.actionTool,
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonTeal
                            )
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (isSystem) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun EmptyAssistantState(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(28.dp)
            )
        }
        Text(
            text = "Namaste! JARVIS VIP 2.0 Online",
            style = MaterialTheme.typography.titleMedium,
            color = CyanGlow
        )
        Text(
            text = "Tap the glowing orb or type in Hindi/English: \"Open YouTube\", \"Call Mom\", or \"Samsung routine chalao\".",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
