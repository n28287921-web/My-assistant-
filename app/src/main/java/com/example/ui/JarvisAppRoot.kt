package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.ai.JarvisAiEngine
import com.example.automation.AndroidAutomationExecutor
import com.example.automation.JarvisAccessibilityService
import com.example.data.preferences.JarvisPreferencesStore
import com.example.data.repository.JarvisRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.ConfirmationActionDialog
import com.example.ui.screens.AssistantScreen
import com.example.ui.screens.AutomationHubScreen
import com.example.ui.screens.SecurityPrivacyScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.screens.buildPermissionChecklist
import com.example.ui.theme.CyanGlow
import com.example.ui.theme.DeepSpaceNavy
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MidnightBlueSurface
import com.example.voice.JarvisVoiceManager
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow

private enum class JarvisTab(
    val label: String,
    val icon: ImageVector,
    val tag: String
) {
    ASSISTANT("JARVIS", Icons.Rounded.AutoAwesome, "nav_assistant"),
    TOOLS("Tools", Icons.Rounded.Build, "nav_tools"),
    AUTOMATION("Devices", Icons.Rounded.DevicesOther, "nav_automation"),
    SECURITY("Privacy", Icons.Rounded.Shield, "nav_privacy")
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

@Composable
fun JarvisAppRoot(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        AuthScreen(onAuthSuccess = { /* AuthStateListener triggers recomposition */ })
    } else {
        val uid = user.uid
        key(uid) {
            AuthenticatedJarvisShell(
                currentUserId = uid,
                userEmail = user.email.orEmpty()
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedJarvisShell(
    currentUserId: String,
    userEmail: String
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember { CredentialManager.create(context) }

    val viewModel: JarvisViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                JarvisViewModel(
                    repository = JarvisRepository(db),
                    aiEngine = JarvisAiEngine(),
                    preferencesStore = JarvisPreferencesStore(app),
                    voiceManager = JarvisVoiceManager(app),
                    automationExecutor = AndroidAutomationExecutor(app),
                    currentUserId = currentUserId
                )
            }
        }
    )

    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val chatState by viewModel.chatMessagesState.collectAsStateWithLifecycle()
    val toolsState by viewModel.toolsState.collectAsStateWithLifecycle()
    val workflowsState by viewModel.workflowsState.collectAsStateWithLifecycle()
    val historyState by viewModel.taskHistoryState.collectAsStateWithLifecycle()
    val memoriesState by viewModel.memoriesState.collectAsStateWithLifecycle()

    val listeningMode by viewModel.listeningMode.collectAsStateWithLifecycle()
    val isSpeaking by viewModel.isSpeaking.collectAsStateWithLifecycle()
    val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
    val partialTranscript by viewModel.partialTranscript.collectAsStateWithLifecycle()
    val voiceStatus by viewModel.voiceStatus.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val pendingConfirmation by viewModel.pendingConfirmation.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()

    val isAccessibilityRunning by JarvisAccessibilityService.isServiceEnabled.collectAsStateWithLifecycle()
    val activePackage by JarvisAccessibilityService.activePackageName.collectAsStateWithLifecycle()

    var selectedTabIndex by rememberSaveable { mutableIntStateOf(0) }
    var permissionRefreshKey by remember { mutableIntStateOf(0) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionRefreshKey++
        if (granted) {
            viewModel.refreshInstalledApps()
        }
    }

    val isPermissionGranted: (String) -> Boolean = remember(permissionRefreshKey) {
        { perm ->
            ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    val hasMicPermission = isPermissionGranted(Manifest.permission.RECORD_AUDIO)
    val permissionChecklist = remember(permissionRefreshKey) {
        buildPermissionChecklist(isPermissionGranted)
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBanner()
        }
    }

    // Back press on secondary tabs returns to primary JARVIS Assistant tab
    BackHandler(enabled = selectedTabIndex != 0) {
        selectedTabIndex = 0
    }

    val selectedTab = JarvisTab.entries[selectedTabIndex]

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(DeepSpaceNavy, MidnightBlueSurface, DeepSpaceNavy))
            )
    ) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = DeepSpaceNavy.copy(alpha = 0f),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "JARVIS VIP 2.0",
                                style = MaterialTheme.typography.titleLarge,
                                color = CyanGlow
                            )
                            Text(
                                text = "Galaxy A51 • HTTPS Gemini AI",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = DeepSpaceNavy.copy(alpha = 0.85f)
                    ),
                    modifier = Modifier.statusBarsPadding()
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MidnightBlueSurface,
                        modifier = Modifier.navigationBarsPadding()
                    ) {
                        JarvisTab.entries.forEachIndexed { idx, tab ->
                            NavigationBarItem(
                                selected = selectedTabIndex == idx,
                                onClick = { selectedTabIndex = idx },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = DeepSpaceNavy,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricCyan,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(containerColor = MidnightBlueSurface) {
                        JarvisTab.entries.forEachIndexed { idx, tab ->
                            NavigationRailItem(
                                selected = selectedTabIndex == idx,
                                onClick = { selectedTabIndex = idx },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = DeepSpaceNavy,
                                    selectedTextColor = ElectricCyan,
                                    indicatorColor = ElectricCyan
                                ),
                                modifier = Modifier.testTag(tab.tag)
                            )
                        }
                    }
                }

                when (selectedTab) {
                    JarvisTab.ASSISTANT -> AssistantScreen(
                        settings = settings,
                        chatState = chatState,
                        listeningMode = listeningMode,
                        isSpeaking = isSpeaking,
                        isThinking = isThinking,
                        partialTranscript = partialTranscript,
                        voiceStatus = voiceStatus,
                        hasMicPermission = hasMicPermission,
                        onRequestMicPermission = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                        onTapSpeak = viewModel::startMicListening,
                        onTapWakeWord = viewModel::startWakeWordMode,
                        onStopVoice = viewModel::stopVoiceListening,
                        onStopSpeaking = viewModel::stopSpeaking,
                        onSendCommand = viewModel::sendCommand,
                        onSelectLanguage = viewModel::setLanguage,
                        onQuickAction = { cat, target, body ->
                            viewModel.triggerDirectAutomation(cat, target, body)
                        },
                        modifier = Modifier.weight(1f)
                    )

                    JarvisTab.TOOLS -> ToolsScreen(
                        toolsState = toolsState,
                        workflowsState = workflowsState,
                        historyState = historyState,
                        onAddTool = viewModel::addTool,
                        onToggleTool = viewModel::toggleTool,
                        onToggleToolConfirm = viewModel::toggleToolConfirmation,
                        onDeleteTool = viewModel::deleteTool,
                        onAddWorkflow = viewModel::addWorkflow,
                        onToggleWorkflow = viewModel::toggleWorkflow,
                        onDeleteWorkflow = viewModel::deleteWorkflow,
                        modifier = Modifier.weight(1f)
                    )

                    JarvisTab.AUTOMATION -> AutomationHubScreen(
                        installedApps = installedApps,
                        isAccessibilityRunning = isAccessibilityRunning,
                        activeForegroundPackage = activePackage,
                        onRefreshApps = viewModel::refreshInstalledApps,
                        onExecuteAction = { cat, target, body ->
                            viewModel.triggerDirectAutomation(cat, target, body)
                        },
                        onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                        modifier = Modifier.weight(1f)
                    )

                    JarvisTab.SECURITY -> SecurityPrivacyScreen(
                        userEmail = userEmail,
                        settings = settings,
                        memoriesState = memoriesState,
                        permissionItems = permissionChecklist,
                        isAccessibilityEnabled = isAccessibilityRunning,
                        onRequestPermission = { perm -> permissionLauncher.launch(perm) },
                        onOpenAppSettings = viewModel::openAppPermissionSettings,
                        onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                        onSelectLanguage = viewModel::setLanguage,
                        onToggleFemaleVoice = viewModel::setFemaleVoiceEnabled,
                        onToggleAutoSpeak = viewModel::setAutoSpeakReplies,
                        onToggleWakeWord = viewModel::setWakeWordEnabled,
                        onToggleSaveMemory = viewModel::setSaveAiMemory,
                        onToggleConfirmSensitive = viewModel::setConfirmSensitiveActions,
                        onAddMemory = viewModel::addManualMemory,
                        onToggleMemory = viewModel::toggleMemory,
                        onDeleteMemory = viewModel::deleteMemory,
                        onClearAllMemories = viewModel::clearAllMemories,
                        onClearChatHistory = viewModel::clearChatHistory,
                        onSignOut = {
                            viewModel.stopVoiceListening()
                            viewModel.stopSpeaking()
                            signOutUser(credentialManager, scope)
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }

    pendingConfirmation?.let { pending ->
        ConfirmationActionDialog(
            pending = pending,
            onConfirm = { target, body -> viewModel.confirmPendingAction(target, body) },
            onCancel = viewModel::cancelPendingAction
        )
    }
}
