package com.example.data.model

enum class VoiceActionType(val label: String, val isSensitive: Boolean = false) {
    FLASHLIGHT_ON("Flashlight ON"),
    FLASHLIGHT_OFF("Flashlight OFF"),
    FLASHLIGHT_TOGGLE("Flashlight"),
    SET_TIMER("Timer"),
    SET_ALARM("Alarm"),
    SHOW_ALARMS("Alarms"),
    ADJUST_VOLUME("Volume"),
    SET_RINGER_MODE("Ringer"),
    OPEN_SETTINGS("Settings"),
    OPEN_APP("Open App"),
    MAKE_CALL("Call", isSensitive = true),
    SEND_SMS("Message", isSensitive = true),
    SEND_EMAIL("Email", isSensitive = true),
    WEB_SEARCH("Web Search"),
    OPEN_URL("Open Link"),
    MAP_SEARCH("Maps"),
    PLAY_MEDIA("Play Media"),
    MEDIA_CONTROL("Media Control"),
    ADD_CALENDAR_EVENT("Calendar"),
    CREATE_NOTE("Note"),
    CLIPBOARD_COPY("Copy"),
    SHARE_TEXT("Share"),
    TAKE_PHOTO("Camera"),
    CHECK_BATTERY("Battery"),
    CHECK_TIME_DATE("Clock"),
    DEVICE_STATUS("Device Status"),
    RUN_MACRO("Routine"),
    ANSWER_ONLY("Answer");

    companion object {
        fun fromRaw(raw: String): VoiceActionType =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: ANSWER_ONLY
    }
}

data class VoiceActionParams(
    val target: String? = null,
    val message: String? = null,
    val title: String? = null,
    val url: String? = null,
    val durationSeconds: Int? = null,
    val hour: Int? = null,
    val minute: Int? = null,
    val volumePercent: Int? = null,
    val stream: String? = null,
    val direction: String? = null,
    val query: String? = null,
    val contactOrNumber: String? = null,
    val settingType: String? = null,
    val mediaCommand: String? = null
)

data class VoiceSubAction(
    val action: VoiceActionType,
    val summary: String,
    val params: VoiceActionParams = VoiceActionParams()
)

data class VoiceCommandPlan(
    val transcript: String,
    val action: VoiceActionType,
    val badge: String,
    val spokenResponse: String,
    val params: VoiceActionParams = VoiceActionParams(),
    val subActions: List<VoiceSubAction> = emptyList()
)

data class StepOutcome(
    val label: String,
    val success: Boolean,
    val detail: String
)

data class ExecutionResult(
    val plan: VoiceCommandPlan,
    val success: Boolean,
    val displayMessage: String,
    val steps: List<StepOutcome> = emptyList(),
    val timestampMs: Long = System.currentTimeMillis()
)

data class DeviceSnapshot(
    val batteryPercent: Int = 0,
    val isCharging: Boolean = false,
    val mediaVolumePercent: Int = 0,
    val mediaVolumeStep: Int = 0,
    val mediaVolumeMax: Int = 15,
    val ringerModeLabel: String = "Normal",
    val isTorchAvailable: Boolean = false,
    val isTorchOn: Boolean = false,
    val networkLabel: String = "Online",
    val formattedTime: String = "",
    val formattedDate: String = ""
)

enum class OrbState {
    IDLE,
    LISTENING,
    THINKING,
    EXECUTING,
    SPEAKING,
    ERROR
}

enum class AppDestination {
    CONTROL,
    ROUTINES,
    ACTIVITY
}

data class AppPreferences(
    val speakReplies: Boolean = true,
    val autoListenLoop: Boolean = false,
    val confirmSensitive: Boolean = true,
    val hapticsEnabled: Boolean = true
)

data class RoutineStepSpec(
    val action: VoiceActionType,
    val summary: String,
    val target: String? = null,
    val value: String? = null
)
