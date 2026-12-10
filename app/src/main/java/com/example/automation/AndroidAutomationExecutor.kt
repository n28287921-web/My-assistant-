package com.example.automation

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.MediaStore
import android.provider.Settings
import androidx.core.content.ContextCompat
import com.example.data.model.ToolCategory

data class AutomationExecutionResult(
    val success: Boolean,
    val summary: String
)

data class InstalledAppInfo(
    val appName: String,
    val packageName: String
)

class AndroidAutomationExecutor(private val context: Context) {

    fun listLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, 0)
        return resolved.mapNotNull { info ->
            val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
            if (pkg == context.packageName) return@mapNotNull null
            val label = info.loadLabel(pm)?.toString().orEmpty().ifBlank { pkg }
            InstalledAppInfo(label, pkg)
        }.distinctBy { it.packageName }.sortedBy { it.appName.lowercase() }
    }

    fun executeAction(
        category: ToolCategory,
        targetValue: String,
        messageBody: String = "",
        payloadOverride: String = ""
    ): AutomationExecutionResult {
        return when (category) {
            ToolCategory.APP_LAUNCH -> launchInstalledApp(targetValue.ifBlank { payloadOverride })
            ToolCategory.WHATSAPP -> openWhatsAppDraft(targetValue, messageBody)
            ToolCategory.CALL -> placeOrDialPhoneCall(targetValue)
            ToolCategory.CAMERA -> openCameraCapture()
            ToolCategory.YOUTUBE -> openYouTubeSearch(targetValue)
            ToolCategory.WEB_SEARCH -> openWebSearch(targetValue)
            ToolCategory.SAMSUNG_ROUTINE -> openSamsungModesAndRoutines(targetValue)
            ToolCategory.VOICE_ACCESS -> openVoiceAccessOrAccessibility()
            ToolCategory.CUSTOM_WORKFLOW -> executeCustomWorkflow(targetValue.ifBlank { payloadOverride })
        }
    }

    private fun launchInstalledApp(queryOrPackage: String): AutomationExecutionResult {
        val clean = queryOrPackage.trim()
        if (clean.isBlank()) {
            return AutomationExecutionResult(false, "No application name was provided.")
        }
        val pm = context.packageManager

        // Try direct package launch first
        pm.getLaunchIntentForPackage(clean)?.let { launchIntent ->
            launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launchIntent)
            return AutomationExecutionResult(true, "Launched $clean")
        }

        // Match by installed app label
        val apps = listLaunchableApps()
        val match = apps.firstOrNull {
            it.appName.equals(clean, ignoreCase = true)
        } ?: apps.firstOrNull {
            it.appName.contains(clean, ignoreCase = true) ||
                it.packageName.contains(clean, ignoreCase = true)
        }

        if (match != null) {
            val launchIntent = pm.getLaunchIntentForPackage(match.packageName)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launchIntent)
                return AutomationExecutionResult(true, "Opened ${match.appName}")
            }
        }

        // Fallback shortcuts for common system screens
        if (clean.contains("setting", ignoreCase = true)) {
            context.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            return AutomationExecutionResult(true, "Opened Android Settings")
        }

        return AutomationExecutionResult(false, "App '$clean' is not installed on this device.")
    }

    private fun openWhatsAppDraft(recipientOrPhone: String, message: String): AutomationExecutionResult {
        val body = message.trim()
        val phoneDigits = recipientOrPhone.filter { it.isDigit() }
        return try {
            val intent = if (phoneDigits.length >= 7) {
                val uri = Uri.parse("https://wa.me/$phoneDigits?text=${Uri.encode(body)}")
                Intent(Intent.ACTION_VIEW, uri).apply {
                    setPackage("com.whatsapp")
                }
            } else {
                Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, body)
                    setPackage("com.whatsapp")
                }
            }
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            AutomationExecutionResult(true, "Opened WhatsApp draft for ${recipientOrPhone.ifBlank { "contact" }}")
        } catch (_: Exception) {
            // Fallback to generic share chooser if WhatsApp isn't installed
            try {
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, body)
                }
                val chooser = Intent.createChooser(shareIntent, "Send drafted message").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                AutomationExecutionResult(true, "WhatsApp not found; opened share chooser with your drafted message.")
            } catch (e: Exception) {
                AutomationExecutionResult(false, "Unable to open messaging chooser: ${e.localizedMessage}")
            }
        }
    }

    private fun placeOrDialPhoneCall(phoneOrContact: String): AutomationExecutionResult {
        val cleaned = phoneOrContact.filter { it.isDigit() || it == '+' }
        if (cleaned.isBlank()) {
            val dialIntent = Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(dialIntent)
            return AutomationExecutionResult(true, "Opened Phone Dialer")
        }
        val uri = Uri.parse("tel:$cleaned")
        val hasCallPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CALL_PHONE
        ) == PackageManager.PERMISSION_GRANTED

        val intent = if (hasCallPerm) {
            Intent(Intent.ACTION_CALL, uri)
        } else {
            Intent(Intent.ACTION_DIAL, uri)
        }.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

        return try {
            context.startActivity(intent)
            val mode = if (hasCallPerm) "Calling" else "Dialer ready for"
            AutomationExecutionResult(true, "$mode $cleaned")
        } catch (e: Exception) {
            AutomationExecutionResult(false, "Unable to open Phone app: ${e.localizedMessage}")
        }
    }

    private fun openCameraCapture(): AutomationExecutionResult {
        return try {
            val intent = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AutomationExecutionResult(true, "Opened Camera for photo capture")
        } catch (_: Exception) {
            try {
                val fallback = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(fallback)
                AutomationExecutionResult(true, "Opened Camera capture")
            } catch (e: Exception) {
                AutomationExecutionResult(false, "Camera unavailable: ${e.localizedMessage}")
            }
        }
    }

    private fun openYouTubeSearch(query: String): AutomationExecutionResult {
        val clean = query.trim()
        val uri = if (clean.isNotBlank()) {
            Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(clean)}")
        } else {
            Uri.parse("https://www.youtube.com")
        }
        return try {
            val ytIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                setPackage("com.google.android.youtube")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(ytIntent)
            AutomationExecutionResult(true, "Opened YouTube for \"$clean\"")
        } catch (_: Exception) {
            val browserIntent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(browserIntent)
            AutomationExecutionResult(true, "Opened YouTube search in browser for \"$clean\"")
        }
    }

    private fun openWebSearch(query: String): AutomationExecutionResult {
        val clean = query.trim()
        val uri = Uri.parse("https://www.google.com/search?q=${Uri.encode(clean)}")
        return try {
            val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            AutomationExecutionResult(true, "Searched Google for \"$clean\"")
        } catch (e: Exception) {
            AutomationExecutionResult(false, "Browser unavailable: ${e.localizedMessage}")
        }
    }

    private fun openSamsungModesAndRoutines(routineHint: String): AutomationExecutionResult {
        val pm = context.packageManager
        val samsungPackages = listOf(
            "com.samsung.android.app.routines",
            "com.samsung.android.bixby.routines"
        )
        for (pkg in samsungPackages) {
            val launch = pm.getLaunchIntentForPackage(pkg)
            if (launch != null) {
                launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(launch)
                return AutomationExecutionResult(
                    true,
                    "Opened Samsung Modes & Routines${if (routineHint.isNotBlank()) " ($routineHint)" else ""}"
                )
            }
        }
        // Fallback to Android Settings / Sound & Modes if running on non-Samsung emulator
        return try {
            context.startActivity(
                Intent(Settings.ACTION_SOUND_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
            AutomationExecutionResult(
                true,
                "Samsung Routines app not detected on this device; opened Android Sound & Modes settings."
            )
        } catch (e: Exception) {
            AutomationExecutionResult(false, "Unable to open Modes & Routines: ${e.localizedMessage}")
        }
    }

    fun openVoiceAccessOrAccessibility(): AutomationExecutionResult {
        val pm = context.packageManager
        val voiceAccessPkg = "com.google.android.apps.accessibility.voiceaccess"
        pm.getLaunchIntentForPackage(voiceAccessPkg)?.let { launch ->
            launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(launch)
            return AutomationExecutionResult(true, "Launched Android Voice Access")
        }
        return openAccessibilitySettings()
    }

    fun openAccessibilitySettings(): AutomationExecutionResult {
        return try {
            val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AutomationExecutionResult(true, "Opened Android Accessibility Settings")
        } catch (e: Exception) {
            AutomationExecutionResult(false, "Cannot open Accessibility Settings: ${e.localizedMessage}")
        }
    }

    fun openAppPermissionSettings(): AutomationExecutionResult {
        return try {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.fromParts("package", context.packageName, null)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            AutomationExecutionResult(true, "Opened App Permissions Settings")
        } catch (e: Exception) {
            AutomationExecutionResult(false, "Cannot open App Settings: ${e.localizedMessage}")
        }
    }

    private fun executeCustomWorkflow(payload: String): AutomationExecutionResult {
        val lower = payload.lowercase()
        return when {
            lower.contains("accessibility:home") -> {
                val ok = JarvisAccessibilityService.performAction(AccessibilityService.GLOBAL_ACTION_HOME)
                AutomationExecutionResult(ok, if (ok) "Navigated Home via Accessibility" else "Enable JARVIS Accessibility Service first.")
            }
            lower.contains("accessibility:back") -> {
                val ok = JarvisAccessibilityService.performAction(AccessibilityService.GLOBAL_ACTION_BACK)
                AutomationExecutionResult(ok, if (ok) "Navigated Back via Accessibility" else "Enable JARVIS Accessibility Service first.")
            }
            lower.contains("accessibility:notifications") -> {
                val ok = JarvisAccessibilityService.performAction(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)
                AutomationExecutionResult(ok, if (ok) "Opened Notifications shade" else "Enable JARVIS Accessibility Service first.")
            }
            lower.startsWith("http://") || lower.startsWith("https://") -> {
                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(payload)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                AutomationExecutionResult(true, "Opened workflow URL")
            }
            lower.contains("youtube") -> openYouTubeSearch("")
            lower.contains("camera") -> openCameraCapture()
            lower.contains("routine") || lower.contains("samsung") -> openSamsungModesAndRoutines(payload)
            else -> launchInstalledApp(payload)
        }
    }
}
