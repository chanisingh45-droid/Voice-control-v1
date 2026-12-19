package com.example.data.repository

import android.content.Context
import com.example.data.local.CommandLogEntity
import com.example.data.local.RoutineEntity
import com.example.data.local.VoiceNoteEntity
import com.example.data.local.VoicePilotDatabase
import com.example.data.model.AppPreferences
import com.example.data.model.RoutineStepSpec
import com.example.data.model.VoiceActionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

class VoicePilotRepository(context: Context) {
    private val db = VoicePilotDatabase.getInstance(context)
    private val commandLogDao = db.commandLogDao()
    private val routineDao = db.routineDao()
    private val voiceNoteDao = db.voiceNoteDao()

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _appPreferences = MutableStateFlow(loadPreferences())
    val appPreferences: StateFlow<AppPreferences> = _appPreferences.asStateFlow()

    val commandLogs: Flow<List<CommandLogEntity>> = commandLogDao.observeAll()
    val routines: Flow<List<RoutineEntity>> = routineDao.observeAll()
    val notes: Flow<List<VoiceNoteEntity>> = voiceNoteDao.observeAll()

    suspend fun logCommand(
        transcript: String,
        actionName: String,
        badge: String,
        spokenResponse: String,
        detailMessage: String,
        success: Boolean
    ) {
        commandLogDao.insert(
            CommandLogEntity(
                transcript = transcript,
                actionName = actionName,
                badge = badge,
                spokenResponse = spokenResponse,
                detailMessage = detailMessage,
                success = success
            )
        )
    }

    suspend fun deleteCommandLog(id: Long) = commandLogDao.deleteById(id)

    suspend fun clearCommandHistory() = commandLogDao.clearAll()

    suspend fun addRoutine(
        name: String,
        triggerPhrase: String,
        description: String,
        iconKey: String,
        steps: List<RoutineStepSpec>
    ) {
        val array = JSONArray()
        steps.forEach { step ->
            val obj = JSONObject().apply {
                put("action", step.action.name)
                put("summary", step.summary)
                step.target?.let { put("target", it) }
                step.value?.let { put("value", it) }
            }
            array.put(obj)
        }
        routineDao.insert(
            RoutineEntity(
                name = name.trim(),
                triggerPhrase = triggerPhrase.trim().lowercase(),
                description = description.trim(),
                stepsJson = array.toString(),
                iconKey = iconKey
            )
        )
    }

    suspend fun toggleRoutineEnabled(routine: RoutineEntity) {
        routineDao.update(routine.copy(enabled = !routine.enabled))
    }

    suspend fun markRoutineRun(id: Long) {
        routineDao.markRun(id, System.currentTimeMillis())
    }

    suspend fun deleteRoutine(id: Long) = routineDao.deleteById(id)

    suspend fun addNote(title: String, content: String) {
        val cleanTitle = title.trim().ifBlank { "Voice Note" }
        val cleanContent = content.trim()
        if (cleanContent.isBlank()) return
        voiceNoteDao.insert(
            VoiceNoteEntity(
                title = cleanTitle,
                content = cleanContent
            )
        )
    }

    suspend fun deleteNote(id: Long) = voiceNoteDao.deleteById(id)

    suspend fun ensureStarterRoutinesSeeded() {
        if (routineDao.count() == 0) {
            routineDao.insertAll(VoicePilotDatabase.defaultStarterRoutines())
        }
    }

    fun parseRoutineSteps(stepsJson: String): List<RoutineStepSpec> {
        return try {
            val array = JSONArray(stepsJson)
            (0 until array.length()).mapNotNull { idx ->
                val obj = array.optJSONObject(idx) ?: return@mapNotNull null
                val action = VoiceActionType.fromRaw(obj.optString("action"))
                val summary = obj.optString("summary", action.label)
                val target = obj.optString("target").takeIf { it.isNotBlank() }
                val value = obj.optString("value").takeIf { it.isNotBlank() }
                RoutineStepSpec(action = action, summary = summary, target = target, value = value)
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun updatePreferences(transform: (AppPreferences) -> AppPreferences) {
        val updated = transform(_appPreferences.value)
        _appPreferences.value = updated
        prefs.edit()
            .putBoolean(KEY_SPEAK_REPLIES, updated.speakReplies)
            .putBoolean(KEY_AUTO_LISTEN, updated.autoListenLoop)
            .putBoolean(KEY_CONFIRM_SENSITIVE, updated.confirmSensitive)
            .putBoolean(KEY_HAPTICS, updated.hapticsEnabled)
            .apply()
    }

    private fun loadPreferences(): AppPreferences = AppPreferences(
        speakReplies = prefs.getBoolean(KEY_SPEAK_REPLIES, true),
        autoListenLoop = prefs.getBoolean(KEY_AUTO_LISTEN, false),
        confirmSensitive = prefs.getBoolean(KEY_CONFIRM_SENSITIVE, true),
        hapticsEnabled = prefs.getBoolean(KEY_HAPTICS, true)
    )

    companion object {
        private const val PREFS_NAME = "voice_pilot_prefs"
        private const val KEY_SPEAK_REPLIES = "speak_replies"
        private const val KEY_AUTO_LISTEN = "auto_listen"
        private const val KEY_CONFIRM_SENSITIVE = "confirm_sensitive"
        private const val KEY_HAPTICS = "haptics"
    }
}
