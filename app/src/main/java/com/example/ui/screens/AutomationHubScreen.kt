package com.example.ui.screens

import android.accessibilityservice.AccessibilityService
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import com.example.automation.InstalledAppInfo
import com.example.automation.JarvisAccessibilityService
import com.example.data.model.ToolCategory
import com.example.ui.components.SectionHeaderCard
import com.example.ui.theme.AmberAlert
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.NeonTeal

@Composable
fun AutomationHubScreen(
    installedApps: List<InstalledAppInfo>,
    isAccessibilityRunning: Boolean,
    activeForegroundPackage: String,
    onRefreshApps: () -> Unit,
    onExecuteAction: (ToolCategory, String, String) -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var appFilter by remember { mutableStateOf("") }
    var whatsappRecipient by remember { mutableStateOf("") }
    var whatsappText by remember { mutableStateOf("") }
    var phoneTarget by remember { mutableStateOf("") }
    var youtubeQuery by remember { mutableStateOf("") }

    val filteredApps = remember(installedApps, appFilter) {
        if (appFilter.isBlank()) installedApps.take(18)
        else installedApps.filter {
            it.appName.contains(appFilter, ignoreCase = true) ||
                it.packageName.contains(appFilter, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 8.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionHeaderCard(
                title = "Android & Samsung Hub",
                subtitle = "Galaxy A51 One UI Routines, Accessibility, Voice Access, Apps & Safe Actions",
                badge = if (isAccessibilityRunning) "ACCESSIBILITY ON" else "INTENT MODE"
            )
        }

        // Samsung Modes & Routines + Camera + Voice Access
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Galaxy A51 & Device Controls", style = MaterialTheme.typography.titleMedium, color = CyanGlow)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onExecuteAction(ToolCategory.SAMSUNG_ROUTINE, "Modes & Routines", "") },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepSpaceNavy),
                            modifier = Modifier.weight(1f).testTag("samsung_routines_button")
                        ) {
                            Icon(Icons.Rounded.Tune, null, Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Samsung Routines", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { onExecuteAction(ToolCategory.CAMERA, "", "") },
                            modifier = Modifier.weight(1f).testTag("camera_launch_button")
                        ) {
                            Icon(Icons.Rounded.CameraAlt, null, Modifier.size(18.dp), tint = ElectricCyan)
                            Spacer(Modifier.width(6.dp))
                            Text("Camera")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onExecuteAction(ToolCategory.VOICE_ACCESS, "", "") },
                            modifier = Modifier.weight(1f).testTag("voice_access_button")
                        ) {
                            Icon(Icons.Rounded.AccessibilityNew, null, Modifier.size(18.dp), tint = NeonTeal)
                            Spacer(Modifier.width(6.dp))
                            Text("Voice Access")
                        }
                        OutlinedButton(
                            onClick = onOpenAccessibilitySettings,
                            modifier = Modifier.weight(1f).testTag("accessibility_settings_button")
                        ) {
                            Text(if (isAccessibilityRunning) "Service Active" else "Enable Service")
                        }
                    }

                    if (isAccessibilityRunning) {
                        Text(
                            text = "Active window: ${activeForegroundPackage.ifBlank { "Ready" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonTeal
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { JarvisAccessibilityService.performAction(AccessibilityService.GLOBAL_ACTION_BACK) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Back")
                            }
                            OutlinedButton(
                                onClick = { JarvisAccessibilityService.performAction(AccessibilityService.GLOBAL_ACTION_HOME) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Home, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Home")
                            }
                            OutlinedButton(
                                onClick = { JarvisAccessibilityService.performAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Notifications, null, Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Shade")
                            }
                        }
                    } else {
                        Text(
                            text = "Accessibility Service is off. Grant permission in Android Accessibility Settings only if you want hands-free Back/Home/Shade gestures.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // WhatsApp Drafter (with Confirmation)
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("WhatsApp Message Drafter (Confirm Gate)", style = MaterialTheme.typography.titleMedium, color = CyanGlow)
                    OutlinedTextField(
                        value = whatsappRecipient,
                        onValueChange = { whatsappRecipient = it },
                        label = { Text("Phone with country code (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = whatsappText,
                        onValueChange = { whatsappText = it },
                        label = { Text("Message in Hindi or English") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onExecuteAction(ToolCategory.WHATSAPP, whatsappRecipient, whatsappText)
                        },
                        enabled = whatsappText.isNotBlank(),
                        colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepSpaceNavy),
                        modifier = Modifier.fillMaxWidth().testTag("draft_whatsapp_button")
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Send, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Review & Send via WhatsApp", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Phone Call & YouTube Search
        item {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Safe Calling & YouTube Search", style = MaterialTheme.typography.titleMedium, color = CyanGlow)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = phoneTarget,
                            onValueChange = { phoneTarget = it },
                            label = { Text("Phone Number") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onExecuteAction(ToolCategory.CALL, phoneTarget, "") },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepSpaceNavy),
                            modifier = Modifier.height(52.dp).testTag("safe_call_button")
                        ) {
                            Icon(Icons.Rounded.Call, "Call with confirmation")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = youtubeQuery,
                            onValueChange = { youtubeQuery = it },
                            label = { Text("YouTube Search") },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = { onExecuteAction(ToolCategory.YOUTUBE, youtubeQuery, "") },
                            colors = ButtonDefaults.buttonColors(containerColor = ElectricCyan, contentColor = DeepSpaceNavy),
                            modifier = Modifier.height(52.dp).testTag("youtube_search_button")
                        ) {
                            Icon(Icons.Rounded.PlayCircle, "Search YouTube")
                        }
                    }
                }
            }
        }

        // Installed Android Apps Launcher
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Installed Apps (${installedApps.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = CyanGlow
                )
                IconButton(onClick = onRefreshApps) {
                    Icon(Icons.Rounded.Refresh, "Refresh installed apps", tint = ElectricCyan)
                }
            }
            OutlinedTextField(
                value = appFilter,
                onValueChange = { appFilter = it },
                placeholder = { Text("Filter installed apps...") },
                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
            )
        }

        items(filteredApps, key = { it.packageName }) { app ->
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(14.dp))
                    .clickable { onExecuteAction(ToolCategory.APP_LAUNCH, app.packageName, "") }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Icon(Icons.Rounded.Apps, null, tint = ElectricCyan, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(app.appName, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = app.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = "Open ${app.appName}",
                        tint = CyanGlow,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
