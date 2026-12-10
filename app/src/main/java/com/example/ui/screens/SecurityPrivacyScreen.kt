package com.example.ui.screens

import android.Manifest
import android.os.Build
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.model.AiMemory
import com.example.data.model.JarvisLanguage
import com.example.data.model.MemoryCategory
import com.example.data.preferences.JarvisSettings
import com.example.ui.DataUiState
import com.example.ui.components.LanguagePillSelector
import com.example.ui.components.SectionHeaderCard
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonTeal

data class PermissionStatusItem(
    val permission: String,
    val title: String,
    val purpose: String,
    val granted: Boolean
)

@Composable
fun SecurityPrivacyScreen(
    userEmail: String,
    settings: JarvisSettings,
    memoriesState: DataUiState<List<AiMemory>>,
    permissionItems: List<PermissionStatusItem>,
    isAccessibilityEnabled: Boolean,
    onRequestPermission: (String) -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onSelectLanguage: (JarvisLanguage) -> Unit,
    onToggleFemaleVoice: (Boolean) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleWakeWord: (Boolean) -> Unit,
    onToggleSaveMemory: (Boolean) -> Unit,
    onToggleConfirmSensitive: (Boolean) -> Unit,
    onAddMemory: (String, MemoryCategory) -> Unit,
    onToggleMemory: (String, Boolean) -> Unit,
    onDeleteMemory: (String) -> Unit,
    onClearAllMemories: () -> Unit,
    onClearChatHistory: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAddMemoryDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderCard(
                title = "Security & Privacy",
                subtitle = "Zero-API-key App Check HTTPS architecture, Permissions & AI Memory Vault",
                badge = "ZERO-TRUST"
            )
        }

        // Security Guarantee Card
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.Security, null, tint = NeonTeal)
                        Spacer(Modifier.width(8.dp))
                        Text("HTTPS Backend & Keyless Security", style = MaterialTheme.typography.titleMedium, color = CyanGlow)
                    }
                    Text(
                        text = "• Signed in as: ${userEmail.ifBlank { "Google Account" }}\n• No Gemini API key is stored in APK source code.\n• All Gemini AI requests route over HTTPS via Firebase AI Logic with App Check device attestation.\n• Sensitive actions (Calls, WhatsApp) enforce explicit confirmation.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // Voice & Privacy Controls
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Voice & Confirmation Controls", style = MaterialTheme.typography.titleMedium, color = CyanGlow)

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Assistant Language", style = MaterialTheme.typography.bodyLarge)
                        LanguagePillSelector(selected = settings.language, onSelect = onSelectLanguage)
                    }

                    SettingSwitchRow(
                        title = "Female Hindi + English Voice",
                        subtitle = "Prefer warm female TTS voice profile",
                        checked = settings.femaleVoiceEnabled,
                        onCheckedChange = onToggleFemaleVoice
                    )
                    SettingSwitchRow(
                        title = "Auto-Speak AI Replies",
                        subtitle = "Read Gemini responses aloud automatically",
                        checked = settings.autoSpeakReplies,
                        onCheckedChange = onToggleAutoSpeak
                    )
                    SettingSwitchRow(
                        title = "\"Hey JARVIS\" Wake Word",
                        subtitle = "Enable hands-free wake phrase watch mode",
                        checked = settings.wakeWordEnabled,
                        onCheckedChange = onToggleWakeWord
                    )
                    SettingSwitchRow(
                        title = "Confirm Sensitive Actions",
                        subtitle = "Always verify calls & WhatsApp drafts before opening",
                        checked = settings.confirmSensitiveActions,
                        onCheckedChange = onToggleConfirmSensitive
                    )
                    SettingSwitchRow(
                        title = "Allow AI Memory Saving",
                        subtitle = "Let JARVIS remember your preferences across chats",
                        checked = settings.saveAiMemory,
                        onCheckedChange = onToggleSaveMemory,
                        testTag = "toggle_save_ai_memory"
                    )
                }
            }
        }

        // Permission Manager
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Permission Manager", style = MaterialTheme.typography.titleMedium, color = CyanGlow)
                        OutlinedButton(onClick = onOpenAppSettings) {
                            Text("System Settings")
                        }
                    }

                    permissionItems.forEach { item ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(
                                    imageVector = if (item.granted) Icons.Rounded.CheckCircle else Icons.Rounded.Warning,
                                    contentDescription = null,
                                    tint = if (item.granted) NeonTeal else AmberAlert,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(item.title, style = MaterialTheme.typography.labelLarge)
                                    Text(
                                        item.purpose,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            if (!item.granted) {
                                Button(
                                    onClick = { onRequestPermission(item.permission) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepSpaceNavy),
                                    modifier = Modifier.testTag("grant_${item.title.lowercase().replace(" ", "_")}")
                                ) {
                                    Text("Grant", fontWeight = FontWeight.Bold)
                                }
                            } else {
                                Text("Granted", style = MaterialTheme.typography.labelMedium, color = NeonTeal)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("JARVIS Accessibility Service", style = MaterialTheme.typography.labelLarge)
                            Text(
                                "Optional hands-free system navigation",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = onOpenAccessibilitySettings) {
                            Text(if (isAccessibilityEnabled) "Enabled" else "Configure")
                        }
                    }
                }
            }
        }

        // Saved AI Memory Vault Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Memory, null, tint = ElectricCyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Saved AI Memory Vault", style = MaterialTheme.typography.titleMedium, color = CyanGlow)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    IconButton(onClick = { showAddMemoryDialog = true }, modifier = Modifier.testTag("add_memory_button")) {
                        Icon(Icons.Rounded.Add, "Add memory", tint = ElectricCyan)
                    }
                    IconButton(onClick = onClearAllMemories, modifier = Modifier.testTag("clear_memories_button")) {
                        Icon(Icons.Rounded.DeleteSweep, "Clear all memories", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        when (memoriesState) {
            is DataUiState.Loading -> item {
                Box(Modifier.fillMaxWidth().padding(16.dp), Alignment.Center) {
                    CircularProgressIndicator(color = ElectricCyan)
                }
            }
            is DataUiState.Error -> item {
                Text(memoriesState.message, color = MaterialTheme.colorScheme.error)
            }
            is DataUiState.Success -> {
                if (memoriesState.data.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "No AI memories saved yet. Add a preference or talk to JARVIS with memory saving enabled.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    }
                } else {
                    items(memoriesState.data, key = { it.id }) { memory ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${MemoryCategory.safeValueOf(memory.category).displayName} • ${memory.language}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CyanGlow
                                    )
                                    Text(memory.content, style = MaterialTheme.typography.bodyMedium)
                                }
                                Switch(
                                    checked = memory.enabled,
                                    onCheckedChange = { onToggleMemory(memory.id, it) }
                                )
                                IconButton(onClick = { onDeleteMemory(memory.id) }) {
                                    Icon(Icons.Rounded.Delete, "Delete memory", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Data & Account Actions
        item {
            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onClearChatHistory,
                    modifier = Modifier.weight(1f).testTag("clear_chat_button")
                ) {
                    Icon(Icons.Rounded.DeleteSweep, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear Chat")
                }
                Button(
                    onClick = onSignOut,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    modifier = Modifier.weight(1f).testTag("sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, null, Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Sign Out")
                }
            }
        }
    }

    if (showAddMemoryDialog) {
        var memoryText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddMemoryDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceVariant,
            title = { Text("Add AI Memory", style = MaterialTheme.typography.titleLarge) },
            text = {
                OutlinedTextField(
                    value = memoryText,
                    onValueChange = { memoryText = it },
                    label = { Text("What should JARVIS remember?") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddMemory(memoryText, MemoryCategory.PREFERENCE)
                        showAddMemoryDialog = false
                    },
                    enabled = memoryText.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepSpaceNavy)
                ) {
                    Text("Save", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showAddMemoryDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String? = null
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(checkedThumbColor = DeepSpaceNavy, checkedTrackColor = ElectricCyan),
            modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
        )
    }
}

fun buildPermissionChecklist(
    isGranted: (String) -> Boolean
): List<PermissionStatusItem> {
    val list = mutableListOf(
        PermissionStatusItem(
            permission = Manifest.permission.RECORD_AUDIO,
            title = "Microphone",
            purpose = "Hindi & English voice commands + Hey JARVIS wake word",
            granted = isGranted(Manifest.permission.RECORD_AUDIO)
        ),
        PermissionStatusItem(
            permission = Manifest.permission.CAMERA,
            title = "Camera",
            purpose = "Voice-triggered photo capture",
            granted = isGranted(Manifest.permission.CAMERA)
        ),
        PermissionStatusItem(
            permission = Manifest.permission.CALL_PHONE,
            title = "Phone Call",
            purpose = "Direct calling after confirmation (Dialer fallback if denied)",
            granted = isGranted(Manifest.permission.CALL_PHONE)
        )
    )
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        list.add(
            PermissionStatusItem(
                permission = Manifest.permission.POST_NOTIFICATIONS,
                title = "Notifications",
                purpose = "Automation reminders & status alerts",
                granted = isGranted(Manifest.permission.POST_NOTIFICATIONS)
            )
        )
    }
    return list
}
