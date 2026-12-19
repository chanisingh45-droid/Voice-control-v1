package com.example.ui

import android.app.Application
import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.actions.PhoneActionExecutor
import com.example.ai.GeminiCommandParser
import com.example.data.local.CommandLogEntity
import com.example.data.local.RoutineEntity
import com.example.data.local.VoiceNoteEntity
import com.example.data.model.AppDestination
import com.example.data.model.AppPreferences
import com.example.data.model.DeviceSnapshot
import com.example.data.model.ExecutionResult
import com.example.data.model.OrbState
import com.example.data.model.RoutineStepSpec
import com.example.data.model.VoiceCommandPlan
import com.example.data.repository.VoicePilotRepository
import com.example.voice.SpeechAndTtsController
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

private const val TAG = "VoicePilotViewModel"

enum class ActivityFilter {
    ALL,
    ACTIONS,
    ANSWERS,
    FAILED
}

data class VoicePilotUiState(
    val currentDestination: AppDestination = AppDestination.CONTROL,
    val orbState: OrbState = OrbState.IDLE,
    val liveTranscript: String = "",
    val quickInput: String = "",
    val lastResult: ExecutionResult? = null,
    val errorMessage: String? = null,
    val pendingConfirmation: VoiceCommandPlan? = null,
    val deviceSnapshot: DeviceSnapshot = DeviceSnapshot(),
    val micPermissionGranted: Boolean = false,
    val showSettingsSheet: Boolean = false,
    val activitySearch: String = "",
    val activityFilter: ActivityFilter = ActivityFilter.ALL,
    val selectedRoutinesTab: Int = 0, // 0 = Routines, 1 = Notes
    val toastMessage: String? = null
)

class VoicePilotViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = VoicePilotRepository(application)
    private val aiParser = GeminiCommandParser()

    private val actionExecutor = PhoneActionExecutor(
        context = application,
        onSaveNote = { title, content ->
            repository.addNote(title, content)
        }
    )

    private val speechController = SpeechAndTtsController(
        context = application,
        onFinalTranscript = { transcript ->
            handleUserUtterance(transcript)
        },
        onSpeechError = { message ->
            _uiState.value = _uiState.value.copy(
                orbState = OrbState.ERROR,
                errorMessage = message
            )
            resetOrbLater(2600L)
        },
        onTtsFinished = {
            onSpeechOutputComplete()
        }
    )

    private val _uiState = MutableStateFlow(VoicePilotUiState())
    val uiState: StateFlow<VoicePilotUiState> = _uiState.asStateFlow()

    val rmsLevel: StateFlow<Float> = speechController.rmsLevel
    val partialText: StateFlow<String> = speechController.partialText
    val appPreferences: StateFlow<AppPreferences> = repository.appPreferences

    val commandLogs: StateFlow<List<CommandLogEntity>> = repository.commandLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val routines: StateFlow<List<RoutineEntity>> = repository.routines
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val notes: StateFlow<List<VoiceNoteEntity>> = repository.notes
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private var lastAutoRestartBlocked = false

    init {
        refreshSnapshot()
        viewModelScope.launch {
            repository.ensureStarterRoutinesSeeded()
        }
        // Poll lightweight telemetry periodically while app is active
        viewModelScope.launch {
            while (isActive) {
                refreshSnapshot()
                delay(4000L)
            }
        }
        // React immediately to live torch changes
        viewModelScope.launch {
            actionExecutor.isTorchOn.collect {
                refreshSnapshot()
            }
        }
    }

    fun setMicPermissionGranted(granted: Boolean) {
        _uiState.value = _uiState.value.copy(micPermissionGranted = granted)
    }

    fun selectDestination(destination: AppDestination) {
        _uiState.value = _uiState.value.copy(currentDestination = destination)
    }

    fun updateQuickInput(value: String) {
        _uiState.value = _uiState.value.copy(quickInput = value)
    }

    fun selectRoutinesTab(index: Int) {
        _uiState.value = _uiState.value.copy(selectedRoutinesTab = index)
    }

    fun updateActivitySearch(query: String) {
        _uiState.value = _uiState.value.copy(activitySearch = query)
    }

    fun updateActivityFilter(filter: ActivityFilter) {
        _uiState.value = _uiState.value.copy(activityFilter = filter)
    }

    fun setShowSettingsSheet(show: Boolean) {
        _uiState.value = _uiState.value.copy(showSettingsSheet = show)
    }

    fun clearToast() {
        _uiState.value = _uiState.value.copy(toastMessage = null)
    }

    fun dismissError() {
        _uiState.value = _uiState.value.copy(
            errorMessage = null,
            orbState = if (_uiState.value.orbState == OrbState.ERROR) OrbState.IDLE else _uiState.value.orbState
        )
    }

    fun refreshSnapshot() {
        _uiState.value = _uiState.value.copy(deviceSnapshot = actionExecutor.getDeviceSnapshot())
    }

    fun onOrbTapped() {
        vibrateTap()
        val current = _uiState.value.orbState
        when (current) {
            OrbState.LISTENING -> {
                lastAutoRestartBlocked = true
                speechController.stopListening()
                _uiState.value = _uiState.value.copy(orbState = OrbState.IDLE)
            }
            OrbState.SPEAKING -> {
                lastAutoRestartBlocked = true
                speechController.stopSpeaking()
                _uiState.value = _uiState.value.copy(orbState = OrbState.IDLE)
            }
            OrbState.THINKING, OrbState.EXECUTING -> {
                // Ignore rapid taps while processing
            }
            OrbState.IDLE, OrbState.ERROR -> {
                lastAutoRestartBlocked = false
                _uiState.value = _uiState.value.copy(
                    orbState = OrbState.LISTENING,
                    liveTranscript = "",
                    errorMessage = null
                )
                speechController.startListening()
            }
        }
    }

    fun submitQuickCommand(text: String? = null) {
        val raw = (text ?: _uiState.value.quickInput).trim()
        if (raw.isBlank()) return
        lastAutoRestartBlocked = true
        _uiState.value = _uiState.value.copy(
            quickInput = "",
            errorMessage = null,
            currentDestination = AppDestination.CONTROL
        )
        handleUserUtterance(raw)
    }

    fun toggleTorchDirect() {
        vibrateTap()
        val next = !_uiState.value.deviceSnapshot.isTorchOn
        val outcome = actionExecutor.setTorchDirect(next)
        refreshSnapshot()
        _uiState.value = _uiState.value.copy(toastMessage = outcome.detail)
    }

    fun adjustMediaVolumeDirect(percent: Int) {
        val outcome = actionExecutor.setMediaVolumePercentDirect(percent)
        refreshSnapshot()
        if (!outcome.success) {
            _uiState.value = _uiState.value.copy(toastMessage = outcome.detail)
        }
    }

    fun toggleMuteDirect() {
        vibrateTap()
        val currentPct = _uiState.value.deviceSnapshot.mediaVolumePercent
        val targetPct = if (currentPct > 0) 0 else 60
        adjustMediaVolumeDirect(targetPct)
    }

    fun confirmPendingAction() {
        val plan = _uiState.value.pendingConfirmation ?: return
        _uiState.value = _uiState.value.copy(pendingConfirmation = null)
        viewModelScope.launch {
            executeAndRecord(plan)
        }
    }

    fun cancelPendingAction() {
        _uiState.value = _uiState.value.copy(
            pendingConfirmation = null,
            orbState = OrbState.IDLE,
            toastMessage = "Action cancelled"
        )
    }

    fun runRoutine(routine: RoutineEntity) {
        vibrateTap()
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                orbState = OrbState.EXECUTING,
                liveTranscript = routine.triggerPhrase,
                errorMessage = null,
                currentDestination = AppDestination.CONTROL
            )
            val steps = repository.parseRoutineSteps(routine.stepsJson)
            val result = actionExecutor.executeRoutineSteps(routine.name, routine.triggerPhrase, steps)
            repository.markRoutineRun(routine.id)
            recordAndSpeak(result)
        }
    }

    fun toggleRoutineEnabled(routine: RoutineEntity) {
        viewModelScope.launch {
            repository.toggleRoutineEnabled(routine)
        }
    }

    fun deleteRoutine(id: Long) {
        viewModelScope.launch {
            repository.deleteRoutine(id)
            _uiState.value = _uiState.value.copy(toastMessage = "Routine removed")
        }
    }

    fun createRoutine(
        name: String,
        triggerPhrase: String,
        description: String,
        iconKey: String,
        steps: List<RoutineStepSpec>
    ) {
        if (name.isBlank() || triggerPhrase.isBlank() || steps.isEmpty()) return
        viewModelScope.launch {
            repository.addRoutine(name, triggerPhrase, description, iconKey, steps)
            _uiState.value = _uiState.value.copy(toastMessage = "Saved \"$name\" routine")
        }
    }

    fun addManualNote(title: String, content: String) {
        if (content.isBlank()) return
        viewModelScope.launch {
            repository.addNote(title, content)
            _uiState.value = _uiState.value.copy(toastMessage = "Note saved")
        }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch {
            repository.deleteNote(id)
            _uiState.value = _uiState.value.copy(toastMessage = "Note deleted")
        }
    }

    fun parseRoutineSteps(stepsJson: String): List<RoutineStepSpec> =
        repository.parseRoutineSteps(stepsJson)

    fun clearHistory() {
        viewModelScope.launch {
            repository.clearCommandHistory()
            _uiState.value = _uiState.value.copy(toastMessage = "Command history cleared")
        }
    }

    fun updatePreference(transform: (AppPreferences) -> AppPreferences) {
        repository.updatePreferences(transform)
    }

    fun testVoiceReply() {
        speechController.speak("VoicePilot is ready. Just tap the orb and say anything.")
    }

    private fun handleUserUtterance(transcript: String) {
        val clean = transcript.trim()
        if (clean.isEmpty()) return

        // Check if utterance matches an enabled custom voice routine first (instant local trigger!)
        val normalized = clean.lowercase()
        val matchedRoutine = routines.value.firstOrNull { routine ->
            routine.enabled && (
                normalized == routine.triggerPhrase.lowercase() ||
                    normalized.contains(routine.triggerPhrase.lowercase())
                )
        }
        if (matchedRoutine != null) {
            runRoutine(matchedRoutine)
            return
        }

        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(
                orbState = OrbState.THINKING,
                liveTranscript = clean,
                errorMessage = null
            )

            try {
                val snapshot = actionExecutor.getDeviceSnapshot()
                val plan = aiParser.parseCommand(clean, snapshot)

                if (plan.action.isSensitive && appPreferences.value.confirmSensitive) {
                    _uiState.value = _uiState.value.copy(
                        orbState = OrbState.IDLE,
                        pendingConfirmation = plan
                    )
                    return@launch
                }

                executeAndRecord(plan)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI parsing timed out", e)
                showCommandError(clean, "Voice understanding timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to parse voice command", e)
                showCommandError(
                    clean,
                    e.localizedMessage ?: "Couldn't understand command. Check connection and try again."
                )
            }
        }
    }

    private suspend fun executeAndRecord(plan: VoiceCommandPlan) {
        _uiState.value = _uiState.value.copy(orbState = OrbState.EXECUTING)
        val result = actionExecutor.executePlan(plan)
        recordAndSpeak(result)
    }

    private suspend fun recordAndSpeak(result: ExecutionResult) {
        refreshSnapshot()
        repository.logCommand(
            transcript = result.plan.transcript,
            actionName = result.plan.action.name,
            badge = result.plan.badge,
            spokenResponse = result.plan.spokenResponse,
            detailMessage = result.displayMessage,
            success = result.success
        )

        _uiState.value = _uiState.value.copy(
            lastResult = result,
            errorMessage = if (result.success) null else result.displayMessage,
            orbState = if (appPreferences.value.speakReplies) OrbState.SPEAKING else OrbState.IDLE
        )

        if (result.success) vibrateTap()

        if (appPreferences.value.speakReplies && result.displayMessage.isNotBlank()) {
            speechController.speak(result.displayMessage)
        } else {
            onSpeechOutputComplete()
        }
    }

    private suspend fun showCommandError(transcript: String, message: String) {
        repository.logCommand(
            transcript = transcript,
            actionName = "ERROR",
            badge = "Error",
            spokenResponse = message,
            detailMessage = message,
            success = false
        )
        _uiState.value = _uiState.value.copy(
            orbState = OrbState.ERROR,
            errorMessage = message
        )
        resetOrbLater(3200L)
    }

    private fun onSpeechOutputComplete() {
        val prefs = appPreferences.value
        if (prefs.autoListenLoop && !lastAutoRestartBlocked && _uiState.value.micPermissionGranted) {
            viewModelScope.launch {
                delay(450L)
                if (!lastAutoRestartBlocked && appPreferences.value.autoListenLoop) {
                    _uiState.value = _uiState.value.copy(orbState = OrbState.LISTENING, liveTranscript = "")
                    speechController.startListening()
                } else {
                    _uiState.value = _uiState.value.copy(orbState = OrbState.IDLE)
                }
            }
        } else {
            _uiState.value = _uiState.value.copy(orbState = OrbState.IDLE)
        }
    }

    private fun resetOrbLater(delayMs: Long) {
        viewModelScope.launch {
            delay(delayMs)
            if (_uiState.value.orbState == OrbState.ERROR) {
                _uiState.value = _uiState.value.copy(orbState = OrbState.IDLE)
            }
        }
    }

    private fun vibrateTap() {
        if (!appPreferences.value.hapticsEnabled) return
        try {
            val app = getApplication<Application>()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val manager = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                manager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(26L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                @Suppress("DEPRECATION")
                vibrator?.vibrate(26L)
            }
        } catch (_: Exception) {
        }
    }

    override fun onCleared() {
        super.onCleared()
        speechController.release()
        actionExecutor.release()
    }
}
