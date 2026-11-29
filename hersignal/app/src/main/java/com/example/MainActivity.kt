package com.example

import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.fragment.app.FragmentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.GeminiService
import com.example.calendar.CalendarReminderManager
import com.example.data.local.HerSignalDatabase
import com.example.data.repository.SymptomRepository
import com.example.firebase.AuthManager
import com.example.firebase.FirestoreSyncManager
import com.example.firebase.configureAppCheck
import com.example.security.BiometricVaultManager
import com.example.security.DemographicsVaultStore
import com.example.security.VaultCryptoManager
import com.example.speech.VoiceRecognitionManager
import com.example.ui.HerSignalViewModel
import com.example.ui.auth.WelcomeLoginScreen
import com.example.ui.brief.VisitBriefScreen
import com.example.ui.calendar.CalendarScreen
import com.example.ui.chat.ClinicalChatDialog
import com.example.ui.components.DispatchHelpSheet
import com.example.ui.components.ManualLogSheet
import com.example.ui.components.MicrophonePopupDialog
import com.example.ui.components.RawTranscriptSheet
import com.example.ui.home.HomeScreen
import com.example.ui.navigation.HerSignalBottomNav
import com.example.ui.navigation.Screen
import com.example.ui.security.SecurityVaultScreen
import com.example.ui.theme.HerSignalTheme
import com.example.ui.theme.HerSignalThemeColors
import com.example.ui.theme.ThemePreferences
import com.example.ui.timeline.TimelineScreen

class MainActivity : FragmentActivity() {

    private lateinit var vaultCryptoManager: VaultCryptoManager
    private lateinit var biometricVaultManager: BiometricVaultManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Step 1: Configure App Check with launch intent before any UI or Firebase operations
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        vaultCryptoManager = VaultCryptoManager(this)
        val database = HerSignalDatabase.getInstance(this, lifecycleScope, vaultCryptoManager)
        val syncManager = FirestoreSyncManager(this)
        val repository = SymptomRepository(database, syncManager, lifecycleScope)
        val voiceManager = VoiceRecognitionManager(this)
        val authManager = AuthManager(this)
        val geminiService = GeminiService()
        val calendarReminderManager = CalendarReminderManager(this)
        biometricVaultManager = BiometricVaultManager(this)
        val demographicsVaultStore = DemographicsVaultStore(this, vaultCryptoManager)
        val themePreferences = ThemePreferences(this)

        setContent {
            val activeThemeMode by themePreferences.themeMode.collectAsState()
            HerSignalTheme(themeMode = activeThemeMode) {
                val viewModel: HerSignalViewModel = viewModel(
                    factory = HerSignalViewModel.Factory(
                        repository = repository,
                        voiceManager = voiceManager,
                        authManager = authManager,
                        geminiService = geminiService,
                        syncManager = syncManager,
                        calendarReminderManager = calendarReminderManager,
                        biometricVaultManager = biometricVaultManager,
                        vaultCryptoManager = vaultCryptoManager,
                        demographicsVaultStore = demographicsVaultStore,
                        themePreferences = themePreferences
                    )
                )

                val isScreenCaptureBlocked by viewModel.isScreenCaptureBlocked.collectAsState()
                LaunchedEffect(isScreenCaptureBlocked) {
                    if (isScreenCaptureBlocked) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }

                val showWelcomeScreen by viewModel.showWelcomeScreen.collectAsState()
                val currentUser by viewModel.currentUser.collectAsState()

                // Initial Entry Point: If user is authenticated, bypass login and land directly on dashboard
                if (showWelcomeScreen && currentUser == null) {
                    WelcomeLoginScreen(
                        viewModel = viewModel,
                        onEnterLocalVault = { viewModel.enterLocalVault() }
                    )
                } else {
                    HerSignalApp(viewModel = viewModel)
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        if (!isChangingConfigurations && ::vaultCryptoManager.isInitialized && ::biometricVaultManager.isInitialized) {
            if (vaultCryptoManager.isAutoLockOnBackground.value) {
                biometricVaultManager.lockVault()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HerSignalApp(viewModel: HerSignalViewModel) {
    val context = LocalContext.current
    val currentScreen by viewModel.currentScreen.collectAsState()
    val selectedLogForInspection by viewModel.selectedLogForInspection.collectAsState()
    val showManualLogSheet by viewModel.showManualLogSheet.collectAsState()
    val showMicrophonePopup by viewModel.showMicrophonePopup.collectAsState()
    val showDispatchSheet by viewModel.showDispatchSheet.collectAsState()
    val showChatDialog by viewModel.showChatDialog.collectAsState()
    val userNotice by viewModel.userNotice.collectAsState()
    val trustedContacts by viewModel.trustedContacts.collectAsState()
    val liveTranscription by viewModel.liveTranscription.collectAsState()
    val parsedTranscript by viewModel.parsedTranscript.collectAsState()
    val isParsingTranscript by viewModel.isParsingTranscript.collectAsState()
    val isListening by viewModel.isListening.collectAsState()
    val isVoiceProcessing by viewModel.isVoiceProcessing.collectAsState()
    val isSavingVoiceLog by viewModel.isSavingVoiceLog.collectAsState()
    val rmsDb by viewModel.rmsDb.collectAsState()
    val voiceError by viewModel.voiceError.collectAsState()
    val latestSavedVoiceLog by viewModel.latestSavedVoiceLog.collectAsState()
    val isBiometricLockEnabled by viewModel.isBiometricLockEnabled.collectAsState()
    val isVaultUnlocked by viewModel.isVaultUnlocked.collectAsState()

    val snackbarHostState = remember { SnackbarHostState() }
    val colors = HerSignalThemeColors.current

    // Handle Android system back press: return to Home tab if on sub-screens
    BackHandler(enabled = currentScreen != Screen.Home) {
        viewModel.navigateTo(Screen.Home)
    }

    LaunchedEffect(userNotice) {
        userNotice?.let { msg ->
            Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
            viewModel.clearUserNotice()
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = colors.background,
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        floatingActionButton = {
            val hideOnLockedVault = currentScreen == Screen.Security && isBiometricLockEnabled && !isVaultUnlocked
            if (currentScreen != Screen.Home && !hideOnLockedVault) {
                FloatingActionButton(
                    onClick = { viewModel.openMicrophonePopup(autoStart = false) },
                    containerColor = colors.teal,
                    contentColor = Color.White,
                    modifier = Modifier.testTag("quick_mic_popup_fab")
                ) {
                    Icon(
                        imageVector = Icons.Default.Mic,
                        contentDescription = "Open voice capture popup"
                    )
                }
            }
        },
        bottomBar = {
            HerSignalBottomNav(
                currentScreen = currentScreen,
                onTabSelected = { screen -> viewModel.navigateTo(screen) }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentScreen) {
                Screen.Home -> HomeScreen(viewModel = viewModel)
                Screen.Timeline -> TimelineScreen(viewModel = viewModel)
                Screen.Calendar -> CalendarScreen(viewModel = viewModel)
                Screen.Brief -> VisitBriefScreen(viewModel = viewModel)
                Screen.Security -> SecurityVaultScreen(viewModel = viewModel)
            }
        }

        // Interactive Microphone Popup Dialog
        if (showMicrophonePopup) {
            MicrophonePopupDialog(
                isListening = isListening,
                isProcessing = isVoiceProcessing,
                isSaving = isSavingVoiceLog,
                rmsDb = rmsDb,
                liveTranscription = liveTranscription,
                voiceError = voiceError,
                latestSavedLog = latestSavedVoiceLog,
                onToggleMic = { viewModel.toggleVoiceCapture() },
                onUseSimulatedPhrase = { phrase -> viewModel.useSimulatedVoicePhrase(phrase) },
                onUsePiiDemoPhrase = { phrase -> viewModel.runPiiMaskingDemo(phrase) },
                onSwitchToType = { viewModel.switchFromMicPopupToManualLog() },
                onCancel = { viewModel.cancelVoiceCaptureAndClosePopup() },
                onDismiss = { viewModel.closeMicrophonePopup() }
            )
        }

        // Citation / Raw Transcript inspection sheet
        if (selectedLogForInspection != null) {
            val transcriptSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            RawTranscriptSheet(
                log = selectedLogForInspection,
                sheetState = transcriptSheetState,
                onDismiss = { viewModel.clearInspectedLog() },
                onDeleteLog = { id -> viewModel.deleteLog(id) }
            )
        }

        // Manual log sheet (Or type symptom note with AI parsing)
        if (showManualLogSheet) {
            val manualLogSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ManualLogSheet(
                initialText = liveTranscription,
                parsedResult = parsedTranscript,
                isParsing = isParsingTranscript,
                sheetState = manualLogSheetState,
                onDismiss = { viewModel.closeManualLogSheet() },
                onTriggerAiParse = { text -> viewModel.parseTranscriptWithGemini(text) },
                onSaveLog = { cat, tags, severity, text, med ->
                    viewModel.saveSymptom(cat, tags, severity, text, med)
                }
            )
        }

        // Emergency Dispatch sheet
        if (showDispatchSheet) {
            val dispatchSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            DispatchHelpSheet(
                trustedContacts = trustedContacts,
                sheetState = dispatchSheetState,
                onDismiss = { viewModel.closeDispatchSheet() }
            )
        }

        // Gemini Multi-turn Clinical Chat sheet
        if (showChatDialog) {
            val chatSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ClinicalChatDialog(
                viewModel = viewModel,
                sheetState = chatSheetState,
                onDismiss = { viewModel.closeChat() }
            )
        }
    }
}
