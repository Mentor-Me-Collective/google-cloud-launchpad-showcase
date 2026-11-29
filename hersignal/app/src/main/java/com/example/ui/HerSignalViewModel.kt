package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.ChatMessage
import com.example.ai.ClinicalGuardrails
import com.example.ai.GeminiService
import com.example.ai.ParsedTranscriptResult
import com.example.ai.RedFlagEmergencyAlert
import com.example.ai.TriageRecommendation
import com.example.data.local.HerSignalDatabase
import com.example.data.model.BriefBulletPoint
import com.example.data.model.ClinicalVisitSynthesis
import com.example.data.model.MedicationItem
import com.example.data.model.PatientDemographics
import com.example.data.model.SymptomLog
import com.example.data.model.TrustedContact
import com.example.data.repository.SymptomRepository
import com.example.export.VisitBriefPdfExporter
import com.example.firebase.AuthManager
import com.example.calendar.CalendarReminderManager
import com.example.calendar.RecoveryCheckInReminder
import com.example.firebase.FirestoreSyncManager
import com.example.firebase.SyncState
import com.example.security.BiometricAvailability
import com.example.security.BiometricVaultManager
import com.example.security.DemographicsVaultStore
import com.example.security.VaultCryptoManager
import com.example.speech.VoiceRecognitionManager
import com.example.ui.navigation.Screen
import com.example.ui.theme.ThemeMode
import com.example.ui.theme.ThemePreferences
import com.google.firebase.auth.FirebaseUser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class HerSignalViewModel(
    private val repository: SymptomRepository,
    private val voiceManager: VoiceRecognitionManager,
    private val authManager: AuthManager,
    private val geminiService: GeminiService,
    private val syncManager: FirestoreSyncManager,
    private val calendarReminderManager: CalendarReminderManager,
    private val biometricVaultManager: BiometricVaultManager,
    private val vaultCryptoManager: VaultCryptoManager,
    private val demographicsVaultStore: DemographicsVaultStore,
    private val themePreferences: ThemePreferences
) : ViewModel() {

    private val _currentScreen = MutableStateFlow<Screen>(Screen.Home)
    val currentScreen: StateFlow<Screen> = _currentScreen.asStateFlow()

    // Secure entry point: bypasses welcome/login screen if user is already authenticated
    private val _showWelcomeScreen = MutableStateFlow(authManager.currentUser.value == null)
    val showWelcomeScreen: StateFlow<Boolean> = _showWelcomeScreen.asStateFlow()
    val authError: StateFlow<String?> = authManager.authError

    val currentUser: StateFlow<FirebaseUser?> = authManager.currentUser
    val isAuthenticating: StateFlow<Boolean> = authManager.isAuthenticating
    val syncState: StateFlow<SyncState> = syncManager.syncState
    val syncMessage: StateFlow<String> = syncManager.syncMessage

    // Biometric Patient Privacy Vault & HIPAA cryptographic hardening states
    val isBiometricLockEnabled: StateFlow<Boolean> = biometricVaultManager.isBiometricLockEnabled
    val isVaultUnlocked: StateFlow<Boolean> = biometricVaultManager.isVaultUnlocked
    val biometricError: StateFlow<String?> = biometricVaultManager.biometricError
    val isHardwareKeystoreActive: StateFlow<Boolean> = vaultCryptoManager.isHardwareKeystoreActive
    val isScreenCaptureBlocked: StateFlow<Boolean> = vaultCryptoManager.isScreenCaptureBlocked
    val isAutoLockOnBackground: StateFlow<Boolean> = vaultCryptoManager.isAutoLockOnBackground
    val vaultKeyAlias: String = vaultCryptoManager.getKeyAlias()

    // Theme Mode (System / Light / Dark)
    val themeMode: StateFlow<ThemeMode> = themePreferences.themeMode

    // Automated 48-hour recovery check-ins & Google Calendar routine
    val scheduledReminders: StateFlow<List<RecoveryCheckInReminder>> = calendarReminderManager.scheduledReminders
    val latestScheduledNotice: StateFlow<String?> = calendarReminderManager.latestScheduledNotice

    val allLogs: StateFlow<List<SymptomLog>> = repository.allLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val recentLogs: StateFlow<List<SymptomLog>> = repository.recentLogs.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val medications: StateFlow<List<MedicationItem>> = repository.medications

    val trustedContacts: StateFlow<List<TrustedContact>> = repository.trustedContacts.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    val anonymizeDemographics: StateFlow<Boolean> = repository.anonymizeDemographics

    val isElenaDemoDataActive: StateFlow<Boolean> = repository.isElenaDemoDataActive.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    val isDemoDataActive: StateFlow<Boolean> = repository.isDemoDataActive.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = false
    )

    // Selected log for citation inspection bottom sheet
    private val _selectedLogForInspection = MutableStateFlow<SymptomLog?>(null)
    val selectedLogForInspection: StateFlow<SymptomLog?> = _selectedLogForInspection.asStateFlow()

    // Timeline Filter Bar selection: "All", "Pain", "Fatigue", "Cognitive", "Post-Op"
    private val _timelineFilter = MutableStateFlow("All")
    val timelineFilter: StateFlow<String> = _timelineFilter.asStateFlow()

    val filteredLogs: StateFlow<List<SymptomLog>> = combine(allLogs, _timelineFilter) { logs, filter ->
        if (filter == "All") logs
        else logs.filter { it.category.equals(filter, ignoreCase = true) || it.tags.any { tag -> tag.contains(filter, ignoreCase = true) } }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Speech recognition states
    val isListening: StateFlow<Boolean> = voiceManager.isListening
    val liveTranscription: StateFlow<String> = voiceManager.transcription
    val voiceError: StateFlow<String?> = voiceManager.errorMessage
    val rmsDb: StateFlow<Float> = voiceManager.rmsDb
    val isVoiceProcessing: StateFlow<Boolean> = voiceManager.isProcessing

    // Zero-friction voice capture success state
    private val _latestSavedVoiceLog = MutableStateFlow<SymptomLog?>(null)
    val latestSavedVoiceLog: StateFlow<SymptomLog?> = _latestSavedVoiceLog.asStateFlow()

    private val _isSavingVoiceLog = MutableStateFlow(false)
    val isSavingVoiceLog: StateFlow<Boolean> = _isSavingVoiceLog.asStateFlow()

    // Manual log sheet state
    private val _showManualLogSheet = MutableStateFlow(false)
    val showManualLogSheet: StateFlow<Boolean> = _showManualLogSheet.asStateFlow()

    // Interactive Microphone Popup state
    private val _showMicrophonePopup = MutableStateFlow(false)
    val showMicrophonePopup: StateFlow<Boolean> = _showMicrophonePopup.asStateFlow()

    // Dispatch help sheet state
    private val _showDispatchSheet = MutableStateFlow(false)
    val showDispatchSheet: StateFlow<Boolean> = _showDispatchSheet.asStateFlow()

    // Multi-turn Gemini chat sheet state
    private val _showChatDialog = MutableStateFlow(false)
    val showChatDialog: StateFlow<Boolean> = _showChatDialog.asStateFlow()

    // Isolated device-local demographics vault (never synced to symptom collections or AI prompts)
    val demographics: StateFlow<PatientDemographics> = demographicsVaultStore.demographics

    // Chat messages history (strictly de-identified)
    private val _chatMessages = MutableStateFlow(
        listOf(
            ChatMessage(
                id = "MSG_001",
                role = "model",
                content = "Hello — I am your HerSignal Clinical AI Care Navigator. I review your de-identified symptom timeline, medications, and scheduled check-ins to surface patterns and help you navigate your care. How are you feeling today?"
            )
        )
    )
    val chatMessages: StateFlow<List<ChatMessage>> = _chatMessages.asStateFlow()

    private val _isChatGenerating = MutableStateFlow(false)
    val isChatGenerating: StateFlow<Boolean> = _isChatGenerating.asStateFlow()

    // AI Transcript parsing state
    private val _isParsingTranscript = MutableStateFlow(false)
    val isParsingTranscript: StateFlow<Boolean> = _isParsingTranscript.asStateFlow()

    private val _parsedTranscript = MutableStateFlow<ParsedTranscriptResult?>(null)
    val parsedTranscript: StateFlow<ParsedTranscriptResult?> = _parsedTranscript.asStateFlow()

    // AI Triage recommendation state (populated after user captures a log or loads Sample Demo Mode)
    private val _latestTriage = MutableStateFlow<TriageRecommendation?>(null)
    val latestTriage: StateFlow<TriageRecommendation?> = _latestTriage.asStateFlow()
    private var lastTriageWasFromDemoEntry: Boolean = false
    private var activeDemoVoiceJob: Job? = null

    // AI-synthesized longitudinal clinical brief (overridden on explicit Re-Synthesize; defaults dynamically from live logs)
    private val _aiSynthesisOverride = MutableStateFlow<ClinicalVisitSynthesis?>(null)
    val clinicalSynthesis: StateFlow<ClinicalVisitSynthesis> = combine(
        allLogs,
        medications,
        _aiSynthesisOverride
    ) { logs, meds, aiOverride ->
        if (aiOverride != null && aiOverride.entryCountSynthesized == logs.size) {
            aiOverride
        } else {
            geminiService.buildDeterministicSynthesis(logs, meds)
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = geminiService.buildDeterministicSynthesis(emptyList(), emptyList())
    )

    private val _isSynthesizingBrief = MutableStateFlow(false)
    val isSynthesizingBrief: StateFlow<Boolean> = _isSynthesizingBrief.asStateFlow()

    // On-device Clinical Guardrails state
    private val _activeRedFlagAlert = MutableStateFlow<RedFlagEmergencyAlert?>(null)
    val activeRedFlagAlert: StateFlow<RedFlagEmergencyAlert?> = _activeRedFlagAlert.asStateFlow()

    private val _lastMaskedCategories = MutableStateFlow<List<String>>(emptyList())
    val lastMaskedCategories: StateFlow<List<String>> = _lastMaskedCategories.asStateFlow()

    private val _lastBriefStrippedCitations = MutableStateFlow(0)
    val lastBriefStrippedCitations: StateFlow<Int> = _lastBriefStrippedCitations.asStateFlow()

    // User notice snackbar / toast
    private val _userNotice = MutableStateFlow<String?>(null)
    val userNotice: StateFlow<String?> = _userNotice.asStateFlow()

    init {
        // Attempt silent sign in on startup and observe sync
        authManager.attemptAutoSignIn(viewModelScope)
        repository.startSyncObservation()

        // Zero-friction voice capture listener: automatically parses with Gemini, saves to Room, and syncs to Firestore
        voiceManager.onSpeechFinalResultListener = { transcript ->
            if (transcript.isNotBlank()) {
                processVoiceRecordingAndSave(transcript)
            }
        }
    }

    fun signInWithGoogle(activity: Activity) {
        authManager.signInWithGoogle(
            activity = activity,
            scope = viewModelScope,
            onSuccess = { user ->
                _showWelcomeScreen.value = false
                _userNotice.value = "Welcome, ${user.displayName ?: user.email}"
                repository.startSyncObservation()
            },
            onError = { err ->
                _userNotice.value = err
            }
        )
    }

    fun signOut() {
        authManager.signOut(viewModelScope) {
            repository.stopSyncObservation()
            biometricVaultManager.lockVault()
            _showWelcomeScreen.value = true
            _userNotice.value = "Signed out of cloud sync. Local vault active."
        }
    }

    fun getBiometricAvailability(): BiometricAvailability {
        return biometricVaultManager.getAvailability()
    }

    fun hasStrongBiometricHardware(): Boolean {
        return biometricVaultManager.hasStrongBiometricHardware()
    }

    fun unlockVaultWithBiometrics(activity: FragmentActivity) {
        biometricVaultManager.authenticateVault(
            activity = activity,
            onSuccess = {
                _userNotice.value = "Patient Privacy Vault unlocked"
            }
        )
    }

    fun unlockVaultFallback() {
        biometricVaultManager.unlockWithoutBiometricFallback()
        _userNotice.value = "Privacy Vault unlocked for this session"
    }

    fun lockVault() {
        biometricVaultManager.lockVault()
        _userNotice.value = "Patient Privacy Vault locked"
    }

    fun setBiometricLockEnabled(enabled: Boolean, activity: FragmentActivity?) {
        if (!enabled && activity != null && biometricVaultManager.getAvailability() == BiometricAvailability.AVAILABLE) {
            // Confirm identity via BiometricPrompt before disabling vault lock
            biometricVaultManager.authenticateVault(
                activity = activity,
                title = "Confirm Identity",
                subtitle = "Authenticate to disable Biometric Vault Lock",
                onSuccess = {
                    biometricVaultManager.setBiometricLockEnabled(false)
                    _userNotice.value = "Biometric Vault Lock disabled"
                }
            )
        } else {
            biometricVaultManager.setBiometricLockEnabled(enabled)
            _userNotice.value = if (enabled) "Biometric Vault Lock enabled" else "Biometric Vault Lock disabled"
        }
    }

    fun getEnrollBiometricIntent(): Intent {
        return biometricVaultManager.buildEnrollBiometricIntent()
    }

    fun setScreenCaptureBlocked(blocked: Boolean) {
        vaultCryptoManager.setScreenCaptureBlocked(blocked)
        _userNotice.value = if (blocked) {
            "Screen capture & recents preview blocked"
        } else {
            "Screen capture protection disabled"
        }
    }

    fun setAutoLockOnBackground(enabled: Boolean) {
        vaultCryptoManager.setAutoLockOnBackground(enabled)
        _userNotice.value = if (enabled) {
            "Auto-lock on background enabled"
        } else {
            "Auto-lock on background disabled"
        }
    }

    fun enterLocalVault() {
        _showWelcomeScreen.value = false
    }

    fun startCleanPrivateVault() {
        if (!anonymizeDemographics.value) {
            repository.setAnonymizeDemographics(true)
        }
        _showWelcomeScreen.value = false
    }

    fun loadElenaDemoData(enterVaultAfterLoad: Boolean = false) {
        viewModelScope.launch {
            repository.loadDemoData()
            calendarReminderManager.loadDemoReminder()
            if (_latestTriage.value == null) {
                _latestTriage.value = DEMO_TRIAGE_RECOMMENDATION
                lastTriageWasFromDemoEntry = true
            }
            if (enterVaultAfterLoad) {
                _showWelcomeScreen.value = false
            }
            _userNotice.value = "Sample Patient Demo (Elena) loaded"
        }
    }

    fun clearElenaDemoData() {
        activeDemoVoiceJob?.cancel()
        activeDemoVoiceJob = null
        viewModelScope.launch {
            val clearedIds = repository.clearDemoData()
            calendarReminderManager.clearDemoReminder(clearedIds)
            _aiSynthesisOverride.value = null
            _lastMaskedCategories.value = emptyList()
            val currentSaved = _latestSavedVoiceLog.value
            if (currentSaved != null &&
                (currentSaved.id in clearedIds || HerSignalDatabase.isDemoFixture(currentSaved.id, currentSaved.transcript))
            ) {
                _latestSavedVoiceLog.value = null
                voiceManager.clearTranscription()
            }
            val inspected = _selectedLogForInspection.value
            if (inspected != null &&
                (inspected.id in clearedIds || HerSignalDatabase.isDemoFixture(inspected.id, inspected.transcript))
            ) {
                _selectedLogForInspection.value = null
            }
            if (_latestTriage.value == DEMO_TRIAGE_RECOMMENDATION || lastTriageWasFromDemoEntry) {
                _latestTriage.value = null
                lastTriageWasFromDemoEntry = false
            }
            _userNotice.value = "Demo fixtures cleared — your private entries remain intact"
        }
    }

    fun showWelcome() {
        _showWelcomeScreen.value = true
    }

    fun launchGoogleCalendarForReminder(context: Context, reminder: RecoveryCheckInReminder) {
        calendarReminderManager.launchGoogleCalendarInsert(context, reminder)
    }

    fun scheduleCustomCheckIn(
        title: String,
        scheduledTimeMillis: Long,
        reason: String,
        medication: String? = null
    ) {
        val reminder = calendarReminderManager.scheduleCustomCheckIn(
            title = title,
            scheduledTimeMillis = scheduledTimeMillis,
            reason = reason,
            medication = medication
        )
        _userNotice.value = "Scheduled check-in for ${reminder.formattedDate}"
    }

    fun dismissCalendarNotice() {
        calendarReminderManager.dismissNotice()
    }

    fun navigateTo(screen: Screen) {
        _currentScreen.value = screen
    }

    fun setTimelineFilter(filter: String) {
        _timelineFilter.value = filter
    }

    fun setAnonymizeDemographics(enabled: Boolean) {
        repository.setAnonymizeDemographics(enabled)
    }

    fun saveDemographics(
        fullName: String,
        age: String,
        biologicalSex: String,
        pronouns: String
    ) {
        demographicsVaultStore.saveDemographics(
            fullName = fullName,
            age = age,
            biologicalSex = biologicalSex,
            pronouns = pronouns
        )
        _userNotice.value = "Optional demographics saved in device-local encrypted vault"
    }

    fun clearDemographics() {
        demographicsVaultStore.clearDemographics()
        _userNotice.value = "Local demographics cleared"
    }

    fun setThemeMode(mode: ThemeMode) {
        themePreferences.setThemeMode(mode)
        _userNotice.value = "Appearance set to ${mode.label}"
    }

    fun cycleThemeMode() {
        val next = themePreferences.cycleThemeMode()
        _userNotice.value = "Theme: ${next.label}"
    }

    fun openMicrophonePopup(autoStart: Boolean = true) {
        _latestSavedVoiceLog.value = null
        _showMicrophonePopup.value = true
        if (autoStart && !voiceManager.isListening.value) {
            voiceManager.startListening()
        }
    }

    fun closeMicrophonePopup() {
        _showMicrophonePopup.value = false
    }

    fun cancelVoiceCaptureAndClosePopup() {
        voiceManager.cancelListening()
        _latestSavedVoiceLog.value = null
        _showMicrophonePopup.value = false
    }

    fun switchFromMicPopupToManualLog() {
        if (voiceManager.isListening.value) {
            voiceManager.cancelListening()
        }
        _showMicrophonePopup.value = false
        _showManualLogSheet.value = true
    }

    fun openManualLogSheet() {
        _showManualLogSheet.value = true
    }

    fun closeManualLogSheet() {
        _showManualLogSheet.value = false
        _parsedTranscript.value = null
    }

    fun openDispatchSheet() {
        _showDispatchSheet.value = true
    }

    fun closeDispatchSheet() {
        _showDispatchSheet.value = false
    }

    fun openChat() {
        _showChatDialog.value = true
    }

    fun closeChat() {
        _showChatDialog.value = false
    }

    fun inspectLogById(id: String) {
        viewModelScope.launch {
            val log = repository.getLogById(id)
            if (log != null) {
                _selectedLogForInspection.value = log
            } else {
                val memoryLog = allLogs.value.firstOrNull { it.id == id }
                _selectedLogForInspection.value = memoryLog
            }
        }
    }

    fun clearInspectedLog() {
        _selectedLogForInspection.value = null
    }

    fun toggleVoiceCapture() {
        if (voiceManager.isListening.value) {
            voiceManager.stopListening()
        } else {
            _latestSavedVoiceLog.value = null
            voiceManager.startListening()
        }
    }

    /**
     * Zero-friction voice capture pipeline:
     * 1. Extracts attributes via Gemini structured schema
     * 2. Automatically persists to local Room SQLite database
     * 3. Syncs seamlessly to Cloud Firestore
     * 4. Updates instant clinical triage recommendation
     */
    fun dismissRedFlagAlert() {
        _activeRedFlagAlert.value = null
    }

    fun clearLastMaskedCategories() {
        _lastMaskedCategories.value = emptyList()
    }

    private fun protectedDemographicNames(): List<String> {
        val fullName = demographics.value.fullName.trim()
        if (fullName.isBlank()) return emptyList()
        val parts = fullName.split(Regex("\\s+")).filter { it.length >= 3 }
        return (listOf(fullName) + parts).distinct()
    }

    fun processVoiceRecordingAndSave(
        transcriptText: String,
        customIdPrefix: String? = null
    ): Job = viewModelScope.launch {
        _isSavingVoiceLog.value = true
        _isParsingTranscript.value = true

        val protectedNames = protectedDemographicNames()
        val inspection = ClinicalGuardrails.inspectInput(
            rawText = transcriptText,
            extraProtectedNames = protectedNames,
            isChat = false
        )
        if (inspection.redFlagAlert != null) {
            _activeRedFlagAlert.value = inspection.redFlagAlert
        }
        _lastMaskedCategories.value = inspection.maskedCategories

        try {
            // 1. Clinical parsing with Gemini using scrubbed payload (local transcript remains verbatim)
            val result = geminiService.parseAudioTranscript(
                rawTranscript = inspection.maskedText,
                extraProtectedNames = protectedNames
            )
            _parsedTranscript.value = result

            // 2. Persist verbatim transcript to Room SQLite + sync to Cloud Firestore
            val logId = repository.saveSymptomLog(
                category = result.category,
                tags = result.tags,
                severity = result.severity,
                transcript = transcriptText,
                clinicalSummary = result.clinicalSummary,
                medicationTaken = result.extractedMedication,
                customIdPrefix = customIdPrefix
            )

            // 3. Expose saved domain log for instant zero-friction confirmation card
            val savedLog = repository.getLogById(logId)
            _latestSavedVoiceLog.value = savedLog

            // 4. Update AI Triage recommendations using scrubbed text
            val triage = geminiService.generateTriageRecommendation(
                category = result.category,
                severity = result.severity,
                notes = inspection.maskedText,
                extraProtectedNames = protectedNames
            )
            lastTriageWasFromDemoEntry = customIdPrefix != null
            _latestTriage.value = triage

            // Automated 48-hour recovery check-in for high-severity flares (7-10) or medication adjustments
            if (result.severity in 7..10 || !result.extractedMedication.isNullOrBlank()) {
                calendarReminderManager.scheduleRecoveryCheckIn(
                    logId = logId,
                    severity = result.severity,
                    category = result.category,
                    medication = result.extractedMedication
                )
            }

            _userNotice.value = "Zero-friction voice note saved & synced ($logId)"
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            // In case of error, still save verbatim note with basic heuristics so zero user effort is lost
            val fallbackLogId = repository.saveSymptomLog(
                category = "Pain",
                tags = listOf("Voice Capture", "Uncategorized"),
                severity = 5,
                transcript = transcriptText,
                customIdPrefix = customIdPrefix
            )
            _latestSavedVoiceLog.value = repository.getLogById(fallbackLogId)
            _userNotice.value = "Voice note saved locally & synced ($fallbackLogId)"
        } finally {
            _isSavingVoiceLog.value = false
            _isParsingTranscript.value = false
        }
    }

    fun dismissSavedVoiceCard() {
        _latestSavedVoiceLog.value = null
        voiceManager.clearTranscription()
    }

    fun parseTranscriptWithGemini(transcriptText: String) {
        viewModelScope.launch {
            _isParsingTranscript.value = true
            _showManualLogSheet.value = true
            val protectedNames = protectedDemographicNames()
            val inspection = ClinicalGuardrails.inspectInput(
                rawText = transcriptText,
                extraProtectedNames = protectedNames,
                isChat = false
            )
            if (inspection.redFlagAlert != null) {
                _activeRedFlagAlert.value = inspection.redFlagAlert
            }
            _lastMaskedCategories.value = inspection.maskedCategories

            val result = geminiService.parseAudioTranscript(
                rawTranscript = inspection.maskedText,
                extraProtectedNames = protectedNames
            )
            _parsedTranscript.value = result
            _isParsingTranscript.value = false

            // Auto-generate triage recommendation using scrubbed text
            val triage = geminiService.generateTriageRecommendation(
                category = result.category,
                severity = result.severity,
                notes = inspection.maskedText,
                extraProtectedNames = protectedNames
            )
            lastTriageWasFromDemoEntry = false
            _latestTriage.value = triage
        }
    }

    fun useSimulatedVoicePhrase(phrase: String) {
        voiceManager.setSimulatedSpeech(phrase, triggerListener = false)
        activeDemoVoiceJob?.cancel()
        activeDemoVoiceJob = processVoiceRecordingAndSave(
            transcriptText = phrase,
            customIdPrefix = HerSignalDatabase.DEMO_SIM_LOG_PREFIX
        )
    }

    fun runPiiMaskingDemo(phrase: String) {
        voiceManager.setSimulatedSpeech(phrase, triggerListener = false)
        activeDemoVoiceJob?.cancel()
        activeDemoVoiceJob = processVoiceRecordingAndSave(
            transcriptText = phrase,
            customIdPrefix = HerSignalDatabase.DEMO_PII_LOG_PREFIX
        )
    }

    fun saveSymptom(
        category: String,
        tags: List<String>,
        severity: Int,
        text: String,
        medicationTaken: String?
    ) {
        viewModelScope.launch {
            val protectedNames = protectedDemographicNames()
            val inspection = ClinicalGuardrails.inspectInput(
                rawText = text,
                extraProtectedNames = protectedNames,
                isChat = false
            )
            if (inspection.redFlagAlert != null) {
                _activeRedFlagAlert.value = inspection.redFlagAlert
            }
            _lastMaskedCategories.value = inspection.maskedCategories

            val logId = repository.saveSymptomLog(
                category = category,
                tags = tags,
                severity = severity,
                transcript = text,
                medicationTaken = medicationTaken
            )
            voiceManager.clearTranscription()
            _showManualLogSheet.value = false
            _parsedTranscript.value = null
            _userNotice.value = "Encrypted symptom log saved ($logId)"

            // Update triage using scrubbed notes
            val triage = geminiService.generateTriageRecommendation(
                category = category,
                severity = severity,
                notes = inspection.maskedText,
                extraProtectedNames = protectedNames
            )
            _latestTriage.value = triage

            // Automated 48-hour recovery check-in for high-severity flares (7-10) or medication adjustments
            if (severity in 7..10 || !medicationTaken.isNullOrBlank()) {
                calendarReminderManager.scheduleRecoveryCheckIn(
                    logId = logId,
                    severity = severity,
                    category = category,
                    medication = medicationTaken
                )
            }
        }
    }

    fun regenerateVisitBriefWithGemini() {
        viewModelScope.launch {
            _isSynthesizingBrief.value = true
            val logs = allLogs.value
            val meds = medications.value
            val protectedNames = protectedDemographicNames()
            val rawSynthesis = geminiService.synthesizeClinicalVisitBrief(
                logs = logs,
                medications = meds,
                extraProtectedNames = protectedNames
            )
            val validated = ClinicalGuardrails.validateVisitBriefSynthesis(
                synthesis = rawSynthesis,
                validLogIds = logs.map { it.id }.toSet()
            )
            _lastBriefStrippedCitations.value = validated.strippedInvalidCitationsCount
            _aiSynthesisOverride.value = validated.synthesis
            _isSynthesizingBrief.value = false
            _userNotice.value = "Clinical brief synthesized across ${validated.synthesis.entryCountSynthesized} entries"
        }
    }

    fun sendChatMessage(text: String) {
        val protectedNames = protectedDemographicNames()
        val inspection = ClinicalGuardrails.inspectInput(
            rawText = text,
            extraProtectedNames = protectedNames,
            isChat = true
        )
        if (inspection.redFlagAlert != null) {
            _activeRedFlagAlert.value = inspection.redFlagAlert
        }
        _lastMaskedCategories.value = inspection.maskedCategories

        val userMsg = ChatMessage(
            id = "USER_${System.currentTimeMillis()}",
            role = "user",
            content = text
        )
        val currentHistory = _chatMessages.value
        _chatMessages.value = currentHistory + userMsg

        val blockedReason = inspection.blockedReason
        if (blockedReason != null) {
            _chatMessages.value = _chatMessages.value + ChatMessage(
                id = "GUARD_${System.currentTimeMillis()}",
                role = "model",
                content = blockedReason
            )
            return
        }

        _isChatGenerating.value = true

        viewModelScope.launch {
            try {
                val modelMsgId = "MODEL_${System.currentTimeMillis()}"
                val responseBuilder = StringBuilder()

                geminiService.sendChatMessageStream(
                    history = currentHistory,
                    userMessage = inspection.maskedText,
                    logs = allLogs.value,
                    medications = medications.value,
                    reminders = scheduledReminders.value,
                    extraProtectedNames = protectedNames
                ).collect { chunk ->
                    responseBuilder.append(chunk)
                    val updated = _chatMessages.value.filterNot { it.id == modelMsgId } +
                            ChatMessage(id = modelMsgId, role = "model", content = responseBuilder.toString())
                    _chatMessages.value = updated
                }

                val validated = ClinicalGuardrails.validateNavigatorOutput(
                    rawText = responseBuilder.toString(),
                    validLogIds = allLogs.value.map { it.id }.toSet()
                )
                if (validated.verifiedContent != responseBuilder.toString()) {
                    _chatMessages.value = _chatMessages.value.filterNot { it.id == modelMsgId } +
                            ChatMessage(id = modelMsgId, role = "model", content = validated.verifiedContent)
                }
            } catch (e: Exception) {
                _chatMessages.value = _chatMessages.value + ChatMessage(
                    id = "ERR_${System.currentTimeMillis()}",
                    role = "model",
                    content = "I encountered an issue connecting to clinical AI: ${e.localizedMessage}. Your device-level vault remains secure."
                )
            } finally {
                _isChatGenerating.value = false
            }
        }
    }

    fun deleteLog(id: String) {
        viewModelScope.launch {
            repository.deleteLog(id)
            if (_selectedLogForInspection.value?.id == id) {
                _selectedLogForInspection.value = null
            }
            _userNotice.value = "Log deleted from vault"
        }
    }

    fun addTrustedContact(name: String, relationship: String, phone: String, notify: Boolean) {
        viewModelScope.launch {
            val id = "TC_" + System.currentTimeMillis().toString().takeLast(4)
            repository.addTrustedContact(
                TrustedContact(
                    id = id,
                    name = name,
                    relationship = relationship,
                    phoneNumber = phone,
                    notifyOnSevereFlare = notify
                )
            )
            _userNotice.value = "Trusted contact synced"
        }
    }

    fun deleteTrustedContact(id: String) {
        viewModelScope.launch {
            repository.deleteTrustedContact(id)
            _userNotice.value = "Contact removed"
        }
    }

    fun clearUserNotice() {
        _userNotice.value = null
    }

    fun exportRawLogs(context: Context) {
        val logs = allLogs.value
        val sb = StringBuilder()
        sb.append("=== HERSIGNAL PATIENT LOCAL VAULT RAW AUDIT LOG ===\n")
        sb.append("Generated: ${SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())}\n")
        sb.append("Cloud Sync: ${syncState.value.name} (Firestore)\n")
        sb.append("Encryption: AES-256 GCM (Device Hardware Keystore)\n")
        sb.append("Total Stored Records: ${logs.size}\n\n")

        logs.forEach { log ->
            sb.append("--------------------------------------------------\n")
            sb.append("LOG ID: ${log.id}\n")
            sb.append("Timestamp: ${log.formattedDate}\n")
            sb.append("Category: ${log.category} | Severity: ${log.severity}/10\n")
            sb.append("Tags: ${log.tags.joinToString(", ")}\n")
            if (!log.medicationTaken.isNullOrBlank()) {
                sb.append("Associated Medication: ${log.medicationTaken}\n")
            }
            sb.append("Clinical Summary: ${log.clinicalSummary}\n")
            sb.append("VERBATIM TRANSCRIPT:\n\"${log.transcript}\"\n\n")
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "HerSignal_Raw_Logs_${System.currentTimeMillis()}.txt")
            putExtra(Intent.EXTRA_TEXT, sb.toString())
        }
        context.startActivity(Intent.createChooser(shareIntent, "Download / Share Raw Patient Logs"))
    }

    fun exportVisitBrief(context: Context) {
        try {
            val generated = VisitBriefPdfExporter.generateClinicianBriefPdf(
                context = context,
                synthesis = clinicalSynthesis.value,
                logs = allLogs.value,
                medications = medications.value,
                demographics = demographics.value,
                anonymizeDemographics = anonymizeDemographics.value
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, generated.contentUri)
                putExtra(Intent.EXTRA_SUBJECT, "HerSignal_Clinician_Visit_Brief.pdf")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Attached: HerSignal Clinical Visit Summary (${allLogs.value.size} longitudinal entries)."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(shareIntent, "Export Clinician Visit Brief (PDF)"))
        } catch (e: Exception) {
            _userNotice.value = "Unable to generate PDF export: ${e.localizedMessage}"
        }
    }

    override fun onCleared() {
        super.onCleared()
        voiceManager.destroy()
        repository.stopSyncObservation()
    }

    class Factory(
        private val repository: SymptomRepository,
        private val voiceManager: VoiceRecognitionManager,
        private val authManager: AuthManager,
        private val geminiService: GeminiService,
        private val syncManager: FirestoreSyncManager,
        private val calendarReminderManager: CalendarReminderManager,
        private val biometricVaultManager: BiometricVaultManager,
        private val vaultCryptoManager: VaultCryptoManager,
        private val demographicsVaultStore: DemographicsVaultStore,
        private val themePreferences: ThemePreferences
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HerSignalViewModel(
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
            ) as T
        }
    }

    companion object {
        private val DEMO_TRIAGE_RECOMMENDATION = TriageRecommendation(
            riskLevel = "Moderate",
            headline = "Morning Joint Flare Kinetic Pattern",
            guidance = "Morning stiffness lasting >45 min indicates inflammatory flare. Prioritize gentle motion before load-bearing.",
            actionableSteps = listOf(
                "Warm hydrotherapy (shower or warm compress) for 15 minutes.",
                "Review morning Methotrexate hydration protocol.",
                "Schedule mid-afternoon supine rest window."
            )
        )
    }
}
