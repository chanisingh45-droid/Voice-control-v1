package com.example.actions

import android.app.NotificationManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.MediaStore
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import com.example.data.model.DeviceSnapshot
import com.example.data.model.ExecutionResult
import com.example.data.model.RoutineStepSpec
import com.example.data.model.StepOutcome
import com.example.data.model.VoiceActionParams
import com.example.data.model.VoiceActionType
import com.example.data.model.VoiceCommandPlan
import com.example.data.model.VoiceSubAction
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private const val TAG = "PhoneActionExecutor"

class PhoneActionExecutor(
    context: Context,
    private val onSaveNote: suspend (title: String, content: String) -> Unit
) {
    private val appContext = context.applicationContext
    private val cameraManager = appContext.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val notificationManager =
        appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
    private val clipboardManager =
        appContext.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    private val connectivityManager =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val torchCameraId: String? = findTorchCameraId()
    private val _isTorchOn = MutableStateFlow(false)
    val isTorchOn: StateFlow<Boolean> = _isTorchOn.asStateFlow()

    private val torchCallback = object : CameraManager.TorchCallback() {
        override fun onTorchModeChanged(cameraId: String, enabled: Boolean) {
            if (cameraId == torchCameraId) {
                _isTorchOn.value = enabled
            }
        }
    }

    init {
        if (torchCameraId != null) {
            try {
                cameraManager?.registerTorchCallback(torchCallback, null)
            } catch (e: Exception) {
                Log.w(TAG, "Unable to register torch callback", e)
            }
        }
    }

    fun release() {
        try {
            cameraManager?.unregisterTorchCallback(torchCallback)
        } catch (_: Exception) {
        }
    }

    private fun findTorchCameraId(): String? {
        val manager = cameraManager ?: return null
        return try {
            manager.cameraIdList.firstOrNull { id ->
                val chars = manager.getCameraCharacteristics(id)
                val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
                val facing = chars.get(CameraCharacteristics.LENS_FACING)
                hasFlash && facing == CameraCharacteristics.LENS_FACING_BACK
            } ?: manager.cameraIdList.firstOrNull { id ->
                manager.getCameraCharacteristics(id)
                    .get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to query camera flash", e)
            null
        }
    }

    fun getDeviceSnapshot(): DeviceSnapshot {
        val batteryIntent = appContext.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) ((level * 100f) / scale).roundToInt() else 0
        val status = batteryIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL

        val stream = AudioManager.STREAM_MUSIC
        val currentVol = audioManager?.getStreamVolume(stream) ?: 0
        val maxVol = (audioManager?.getStreamMaxVolume(stream) ?: 15).coerceAtLeast(1)
        val volPct = ((currentVol * 100f) / maxVol).roundToInt()

        val ringerLabel = when (audioManager?.ringerMode) {
            AudioManager.RINGER_MODE_SILENT -> "Silent"
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
            else -> "Normal"
        }

        val networkLabel = readNetworkLabel()
        val now = Date()
        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault()).format(now)
        val dateFmt = SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now)

        return DeviceSnapshot(
            batteryPercent = batteryPct,
            isCharging = isCharging,
            mediaVolumePercent = volPct,
            mediaVolumeStep = currentVol,
            mediaVolumeMax = maxVol,
            ringerModeLabel = ringerLabel,
            isTorchAvailable = torchCameraId != null,
            isTorchOn = _isTorchOn.value,
            networkLabel = networkLabel,
            formattedTime = timeFmt,
            formattedDate = dateFmt
        )
    }

    private fun readNetworkLabel(): String {
        val cm = connectivityManager ?: return "Unknown"
        return try {
            val active = cm.activeNetwork ?: return "Offline"
            val caps = cm.getNetworkCapabilities(active) ?: return "Offline"
            when {
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
                else -> "Connected"
            }
        } catch (_: Exception) {
            "Online"
        }
    }

    fun setTorchDirect(enabled: Boolean): StepOutcome {
        val id = torchCameraId
            ?: return StepOutcome("Flashlight", false, "No flash hardware found on this device.")
        return try {
            cameraManager?.setTorchMode(id, enabled)
            _isTorchOn.value = enabled
            StepOutcome(
                label = if (enabled) "Flashlight ON" else "Flashlight OFF",
                success = true,
                detail = if (enabled) "Camera torch turned on." else "Camera torch turned off."
            )
        } catch (e: Exception) {
            Log.e(TAG, "Torch error", e)
            StepOutcome("Flashlight", false, e.localizedMessage ?: "Could not toggle flashlight.")
        }
    }

    fun setMediaVolumePercentDirect(percent: Int): StepOutcome {
        val am = audioManager
            ?: return StepOutcome("Volume", false, "Audio service unavailable.")
        val clamped = percent.coerceIn(0, 100)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((clamped / 100f) * max).roundToInt().coerceIn(0, max)
        am.setStreamVolume(AudioManager.STREAM_MUSIC, target, AudioManager.FLAG_SHOW_UI)
        return StepOutcome("Media Volume", true, "Media volume set to $clamped%.")
    }

    suspend fun executePlan(plan: VoiceCommandPlan): ExecutionResult {
        return if (plan.action == VoiceActionType.RUN_MACRO && plan.subActions.isNotEmpty()) {
            val outcomes = plan.subActions.map { sub ->
                executeSingle(sub.action, sub.params, plan.transcript)
            }
            val anySuccess = outcomes.any { it.success }
            val allSuccess = outcomes.all { it.success }
            val message = when {
                allSuccess -> plan.spokenResponse.ifBlank { "Completed ${outcomes.size} actions." }
                anySuccess -> "Completed ${outcomes.count { it.success }} of ${outcomes.size} steps."
                else -> outcomes.firstOrNull()?.detail ?: "Routine could not execute."
            }
            ExecutionResult(
                plan = plan,
                success = anySuccess,
                displayMessage = message,
                steps = outcomes
            )
        } else {
            val outcome = executeSingle(plan.action, plan.params, plan.transcript)
            val resolvedMessage = when {
                plan.action in setOf(
                    VoiceActionType.CHECK_BATTERY,
                    VoiceActionType.CHECK_TIME_DATE,
                    VoiceActionType.DEVICE_STATUS
                ) -> outcome.detail
                plan.action == VoiceActionType.ANSWER_ONLY -> plan.spokenResponse
                outcome.success -> plan.spokenResponse.ifBlank { outcome.detail }
                else -> outcome.detail
            }
            ExecutionResult(
                plan = plan.copy(spokenResponse = resolvedMessage),
                success = outcome.success,
                displayMessage = resolvedMessage,
                steps = if (plan.action == VoiceActionType.ANSWER_ONLY) emptyList() else listOf(outcome)
            )
        }
    }

    suspend fun executeRoutineSteps(
        routineName: String,
        triggerPhrase: String,
        steps: List<RoutineStepSpec>
    ): ExecutionResult {
        val subActions = steps.map { spec ->
            VoiceSubAction(
                action = spec.action,
                summary = spec.summary,
                params = routineStepToParams(spec)
            )
        }
        val outcomes = subActions.map { sub -> executeSingle(sub.action, sub.params, triggerPhrase) }
        val okCount = outcomes.count { it.success }
        val summaryMsg = if (okCount == outcomes.size) {
            "Ran $routineName — all $okCount steps completed."
        } else {
            "Ran $routineName — $okCount of ${outcomes.size} steps completed."
        }
        val plan = VoiceCommandPlan(
            transcript = triggerPhrase,
            action = VoiceActionType.RUN_MACRO,
            badge = "Routine · $routineName",
            spokenResponse = summaryMsg,
            subActions = subActions
        )
        return ExecutionResult(
            plan = plan,
            success = okCount > 0,
            displayMessage = summaryMsg,
            steps = outcomes
        )
    }

    private fun routineStepToParams(spec: RoutineStepSpec): VoiceActionParams {
        return when (spec.action) {
            VoiceActionType.ADJUST_VOLUME -> VoiceActionParams(
                stream = spec.target ?: "media",
                direction = "set",
                volumePercent = spec.value?.toIntOrNull() ?: 50
            )
            VoiceActionType.SET_TIMER -> VoiceActionParams(
                durationSeconds = spec.value?.toIntOrNull() ?: 300,
                title = spec.target ?: "Timer"
            )
            VoiceActionType.SET_ALARM -> {
                val parts = spec.value?.split(":")
                VoiceActionParams(
                    hour = parts?.getOrNull(0)?.toIntOrNull() ?: 7,
                    minute = parts?.getOrNull(1)?.toIntOrNull() ?: 0,
                    title = spec.target ?: "Alarm"
                )
            }
            VoiceActionType.OPEN_APP -> VoiceActionParams(target = spec.target)
            VoiceActionType.OPEN_SETTINGS -> VoiceActionParams(settingType = spec.target ?: "main")
            VoiceActionType.WEB_SEARCH -> VoiceActionParams(query = spec.target)
            VoiceActionType.SET_RINGER_MODE -> VoiceActionParams(direction = spec.value ?: "normal")
            VoiceActionType.CREATE_NOTE -> VoiceActionParams(title = spec.target, message = spec.value)
            else -> VoiceActionParams(target = spec.target, message = spec.value)
        }
    }

    private suspend fun executeSingle(
        action: VoiceActionType,
        params: VoiceActionParams,
        rawTranscript: String
    ): StepOutcome {
        return when (action) {
            VoiceActionType.FLASHLIGHT_ON -> setTorchDirect(true)
            VoiceActionType.FLASHLIGHT_OFF -> setTorchDirect(false)
            VoiceActionType.FLASHLIGHT_TOGGLE -> setTorchDirect(!_isTorchOn.value)
            VoiceActionType.SET_TIMER -> startTimer(params)
            VoiceActionType.SET_ALARM -> setAlarm(params)
            VoiceActionType.SHOW_ALARMS -> launchSafe(
                Intent(AlarmClock.ACTION_SHOW_ALARMS),
                "Alarms",
                "Opened clock alarms."
            )
            VoiceActionType.ADJUST_VOLUME -> adjustVolume(params)
            VoiceActionType.SET_RINGER_MODE -> setRingerMode(params)
            VoiceActionType.OPEN_SETTINGS -> openSettings(params.settingType)
            VoiceActionType.OPEN_APP -> openApp(params.target ?: rawTranscript)
            VoiceActionType.MAKE_CALL -> dialNumber(params.contactOrNumber ?: params.target)
            VoiceActionType.SEND_SMS -> composeSms(params.contactOrNumber ?: params.target, params.message)
            VoiceActionType.SEND_EMAIL -> composeEmail(params.contactOrNumber, params.title, params.message)
            VoiceActionType.WEB_SEARCH -> searchWeb(params.query ?: params.target ?: rawTranscript)
            VoiceActionType.OPEN_URL -> openUrl(params.url ?: params.target)
            VoiceActionType.MAP_SEARCH -> openMaps(params.query ?: params.target)
            VoiceActionType.PLAY_MEDIA -> playMedia(params.query ?: params.target)
            VoiceActionType.MEDIA_CONTROL -> dispatchMediaKey(params.mediaCommand)
            VoiceActionType.ADD_CALENDAR_EVENT -> addCalendarEvent(params.title, params.message)
            VoiceActionType.CREATE_NOTE -> {
                val content = params.message ?: params.query ?: rawTranscript
                val title = params.title ?: params.target ?: "Voice Note"
                onSaveNote(title, content)
                StepOutcome("Saved Note", true, "Saved \"$title\" to Notes.")
            }
            VoiceActionType.CLIPBOARD_COPY -> {
                val text = params.message ?: params.query ?: rawTranscript
                clipboardManager?.setPrimaryClip(ClipData.newPlainText("VoicePilot", text))
                StepOutcome("Copied", true, "Copied text to clipboard.")
            }
            VoiceActionType.SHARE_TEXT -> {
                val text = params.message ?: params.query ?: rawTranscript
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, text)
                }
                val chooser = Intent.createChooser(shareIntent, "Share via VoicePilot")
                launchSafe(chooser, "Share", "Opened share sheet.")
            }
            VoiceActionType.TAKE_PHOTO -> launchSafe(
                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                "Camera",
                "Opened the camera."
            )
            VoiceActionType.CHECK_BATTERY -> {
                val snap = getDeviceSnapshot()
                val chargingText = if (snap.isCharging) "and charging" else "on battery"
                StepOutcome("Battery", true, "Your battery is at ${snap.batteryPercent}% $chargingText.")
            }
            VoiceActionType.CHECK_TIME_DATE -> {
                val snap = getDeviceSnapshot()
                StepOutcome("Clock", true, "It is ${snap.formattedTime} on ${snap.formattedDate}.")
            }
            VoiceActionType.DEVICE_STATUS -> {
                val snap = getDeviceSnapshot()
                val torchText = if (snap.isTorchOn) "on" else "off"
                val detail = "Battery ${snap.batteryPercent}%, media volume ${snap.mediaVolumePercent}%, " +
                    "ringer ${snap.ringerModeLabel.lowercase()}, flashlight $torchText, " +
                    "network ${snap.networkLabel}."
                StepOutcome("Device Status", true, detail)
            }
            VoiceActionType.RUN_MACRO -> StepOutcome("Routine", true, "Multi-step routine ready.")
            VoiceActionType.ANSWER_ONLY -> StepOutcome("Answer", true, "Responded directly.")
        }
    }

    private fun startTimer(params: VoiceActionParams): StepOutcome {
        val seconds = (params.durationSeconds ?: 60).coerceAtLeast(1)
        val label = params.title ?: "VoicePilot Timer"
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, seconds)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        val formatted = formatDuration(seconds)
        return launchSafe(intent, "Timer · $formatted", "Started a $formatted timer for $label.")
    }

    private fun setAlarm(params: VoiceActionParams): StepOutcome {
        val hour = (params.hour ?: 7).coerceIn(0, 23)
        val minute = (params.minute ?: 0).coerceIn(0, 59)
        val label = params.title ?: "VoicePilot Alarm"
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour)
            putExtra(AlarmClock.EXTRA_MINUTES, minute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label)
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
        }
        val displayTime = String.format(Locale.getDefault(), "%02d:%02d", hour, minute)
        return launchSafe(intent, "Alarm · $displayTime", "Setting an alarm for $displayTime.")
    }

    private fun adjustVolume(params: VoiceActionParams): StepOutcome {
        val am = audioManager ?: return StepOutcome("Volume", false, "Audio service unavailable.")
        val streamType = when (params.stream?.lowercase()) {
            "ring", "ringer" -> AudioManager.STREAM_RING
            "alarm" -> AudioManager.STREAM_ALARM
            "notification", "notif" -> AudioManager.STREAM_NOTIFICATION
            else -> AudioManager.STREAM_MUSIC
        }
        val streamLabel = when (streamType) {
            AudioManager.STREAM_RING -> "Ring"
            AudioManager.STREAM_ALARM -> "Alarm"
            AudioManager.STREAM_NOTIFICATION -> "Notification"
            else -> "Media"
        }
        val max = am.getStreamMaxVolume(streamType).coerceAtLeast(1)
        val current = am.getStreamVolume(streamType)
        val direction = params.direction?.lowercase().orEmpty()

        return try {
            val message = when {
                params.volumePercent != null -> {
                    val pct = params.volumePercent.coerceIn(0, 100)
                    val target = ((pct / 100f) * max).roundToInt().coerceIn(0, max)
                    am.setStreamVolume(streamType, target, AudioManager.FLAG_SHOW_UI)
                    "$streamLabel volume set to $pct%."
                }
                direction == "mute" -> {
                    am.setStreamVolume(streamType, 0, AudioManager.FLAG_SHOW_UI)
                    "$streamLabel volume muted."
                }
                direction == "max" -> {
                    am.setStreamVolume(streamType, max, AudioManager.FLAG_SHOW_UI)
                    "$streamLabel volume set to maximum."
                }
                direction == "unmute" -> {
                    val target = (max * 0.5f).roundToInt().coerceAtLeast(1)
                    am.setStreamVolume(streamType, target, AudioManager.FLAG_SHOW_UI)
                    "$streamLabel volume unmuted to 50%."
                }
                direction == "down" -> {
                    val step = (max / 5).coerceAtLeast(1)
                    val target = (current - step).coerceAtLeast(0)
                    am.setStreamVolume(streamType, target, AudioManager.FLAG_SHOW_UI)
                    val pct = ((target * 100f) / max).roundToInt()
                    "$streamLabel volume lowered to $pct%."
                }
                else -> {
                    val step = (max / 5).coerceAtLeast(1)
                    val target = (current + step).coerceAtMost(max)
                    am.setStreamVolume(streamType, target, AudioManager.FLAG_SHOW_UI)
                    val pct = ((target * 100f) / max).roundToInt()
                    "$streamLabel volume raised to $pct%."
                }
            }
            StepOutcome("$streamLabel Volume", true, message)
        } catch (e: SecurityException) {
            openSettings("sound")
            StepOutcome("Volume", false, "Opened Sound settings because Do Not Disturb restricts this change.")
        }
    }

    private fun setRingerMode(params: VoiceActionParams): StepOutcome {
        val am = audioManager ?: return StepOutcome("Ringer", false, "Audio service unavailable.")
        val targetMode = when (params.direction?.lowercase()) {
            "silent", "mute" -> AudioManager.RINGER_MODE_SILENT
            "vibrate" -> AudioManager.RINGER_MODE_VIBRATE
            else -> AudioManager.RINGER_MODE_NORMAL
        }
        val modeLabel = when (targetMode) {
            AudioManager.RINGER_MODE_SILENT -> "Silent"
            AudioManager.RINGER_MODE_VIBRATE -> "Vibrate"
            else -> "Normal"
        }
        return if (targetMode == AudioManager.RINGER_MODE_SILENT &&
            notificationManager?.isNotificationPolicyAccessGranted == false
        ) {
            launchSafe(
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS),
                "DND Access",
                "Please allow Do Not Disturb access to switch to silent mode."
            )
        } else {
            try {
                am.ringerMode = targetMode
                StepOutcome("Ringer · $modeLabel", true, "Ringer mode set to $modeLabel.")
            } catch (e: SecurityException) {
                openSettings("sound")
                StepOutcome("Ringer", false, "Opened Sound settings because system policy blocked the change.")
            }
        }
    }

    private fun openSettings(settingType: String?): StepOutcome {
        val (action, label) = when (settingType?.lowercase()?.trim()) {
            "wifi", "wi-fi", "internet" -> Settings.ACTION_WIFI_SETTINGS to "Wi-Fi Settings"
            "bluetooth", "bt" -> Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth Settings"
            "display", "brightness", "screen" -> Settings.ACTION_DISPLAY_SETTINGS to "Display Settings"
            "sound", "audio", "volume" -> Settings.ACTION_SOUND_SETTINGS to "Sound Settings"
            "battery", "power" -> Settings.ACTION_BATTERY_SAVER_SETTINGS to "Battery Settings"
            "location", "gps" -> Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Location Settings"
            "airplane", "flight" -> Settings.ACTION_AIRPLANE_MODE_SETTINGS to "Airplane Mode"
            "notifications", "notif" -> Settings.ACTION_APP_NOTIFICATION_SETTINGS to "Notifications"
            "apps", "applications" -> Settings.ACTION_APPLICATION_SETTINGS to "App Settings"
            "security", "privacy" -> Settings.ACTION_SECURITY_SETTINGS to "Security Settings"
            "date", "time" -> Settings.ACTION_DATE_SETTINGS to "Date & Time"
            "accessibility" -> Settings.ACTION_ACCESSIBILITY_SETTINGS to "Accessibility"
            else -> Settings.ACTION_SETTINGS to "Settings"
        }
        val intent = Intent(action).apply {
            if (action == Settings.ACTION_APP_NOTIFICATION_SETTINGS) {
                putExtra(Settings.EXTRA_APP_PACKAGE, appContext.packageName)
            }
        }
        return launchSafe(intent, label, "Opened $label.")
    }

    private fun openApp(rawName: String): StepOutcome {
        val normalized = rawName.trim().lowercase()
        val pm = appContext.packageManager

        // Special intent-based apps that work everywhere
        when {
            "camera" in normalized -> return launchSafe(
                Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA),
                "Camera",
                "Opened Camera."
            )
            "setting" in normalized -> return openSettings("main")
            "phone" in normalized || "dialer" in normalized -> return launchSafe(
                Intent(Intent.ACTION_DIAL),
                "Phone",
                "Opened Phone."
            )
            "clock" in normalized || "alarm" in normalized -> return launchSafe(
                Intent(AlarmClock.ACTION_SHOW_ALARMS),
                "Clock",
                "Opened Clock."
            )
            "browser" in normalized || "web" in normalized -> return openUrl("https://www.google.com")
        }

        val knownPackages = listOf(
            "youtube" to "com.google.android.youtube",
            "maps" to "com.google.android.apps.maps",
            "google maps" to "com.google.android.apps.maps",
            "chrome" to "com.android.chrome",
            "gmail" to "com.google.android.gm",
            "email" to "com.google.android.gm",
            "mail" to "com.google.android.gm",
            "spotify" to "com.spotify.music",
            "calendar" to "com.google.android.calendar",
            "calculator" to "com.google.android.calculator",
            "photos" to "com.google.android.apps.photos",
            "gallery" to "com.google.android.apps.photos",
            "messages" to "com.google.android.apps.messaging",
            "sms" to "com.google.android.apps.messaging",
            "play store" to "com.android.vending",
            "whatsapp" to "com.whatsapp"
        )

        val matchedPackage = knownPackages.firstOrNull { (key, _) -> key in normalized }?.second
        if (matchedPackage != null) {
            pm.getLaunchIntentForPackage(matchedPackage)?.let { launchIntent ->
                return launchSafe(launchIntent, rawName.replaceFirstChar { it.titlecase() }, "Opened $rawName.")
            }
        }

        // Dynamic search among visible launcher activities
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val activities = pm.queryIntentActivities(launcherIntent, PackageManager.MATCH_DEFAULT_ONLY)
        val dynamicMatch = activities.firstOrNull { info ->
            val label = info.loadLabel(pm).toString().lowercase()
            label.contains(normalized) || normalized.contains(label)
        }
        if (dynamicMatch != null) {
            val foundPkg = dynamicMatch.activityInfo.packageName
            pm.getLaunchIntentForPackage(foundPkg)?.let { launchIntent ->
                val appLabel = dynamicMatch.loadLabel(pm).toString()
                return launchSafe(launchIntent, appLabel, "Opened $appLabel.")
            }
        }

        return StepOutcome("Open App", false, "Could not find $rawName installed on this phone.")
    }

    private fun dialNumber(raw: String?): StepOutcome {
        val target = raw?.trim().orEmpty()
        if (target.isBlank()) {
            return launchSafe(Intent(Intent.ACTION_DIAL), "Phone Dialer", "Opened the phone dialer.")
        }
        val digits = target.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }
        return if (digits.length >= 3) {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$digits"))
            launchSafe(intent, "Dial · $target", "Ready to call $target.")
        } else {
            launchSafe(
                Intent(Intent.ACTION_DIAL),
                "Phone Dialer",
                "Opened the dialer for $target. Please include a phone number to pre-fill."
            )
        }
    }

    private fun composeSms(recipient: String?, message: String?): StepOutcome {
        val cleanRecipient = recipient?.filter { it.isDigit() || it == '+' }.orEmpty()
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$cleanRecipient")).apply {
            if (!message.isNullOrBlank()) {
                putExtra("sms_body", message)
            }
        }
        val label = if (cleanRecipient.isNotBlank()) "Message · $cleanRecipient" else "Message"
        return launchSafe(intent, label, "Opened Messages with your draft ready.")
    }

    private fun composeEmail(recipient: String?, subject: String?, body: String?): StepOutcome {
        val target = recipient?.takeIf { "@" in it }.orEmpty()
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$target")).apply {
            if (!subject.isNullOrBlank()) putExtra(Intent.EXTRA_SUBJECT, subject)
            if (!body.isNullOrBlank()) putExtra(Intent.EXTRA_TEXT, body)
        }
        return launchSafe(intent, "Email Draft", "Opened your email app with the draft ready.")
    }

    private fun searchWeb(query: String): StepOutcome {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val urlIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=$encoded"))
        return launchSafe(urlIntent, "Search", "Searching for \"$query\".")
    }

    private fun openUrl(rawUrl: String?): StepOutcome {
        val candidate = rawUrl?.trim().orEmpty()
        if (candidate.isBlank()) {
            return StepOutcome("Open Link", false, "No URL was provided.")
        }
        val normalized = when {
            candidate.startsWith("https://", ignoreCase = true) ||
                candidate.startsWith("http://", ignoreCase = true) -> candidate
            else -> "https://$candidate"
        }
        val uri = Uri.parse(normalized)
        val scheme = uri.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") {
            return StepOutcome("Open Link", false, "Unsupported link scheme.")
        }
        return launchSafe(Intent(Intent.ACTION_VIEW, uri), "Open Link", "Opened $normalized.")
    }

    private fun openMaps(query: String?): StepOutcome {
        val q = query?.trim().orEmpty()
        if (q.isBlank()) {
            return StepOutcome("Maps", false, "Please say a place or destination.")
        }
        val encoded = Uri.encode(q)
        val geoIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$encoded"))
        return launchSafe(geoIntent, "Maps · $q", "Showing \"$q\" on Maps.").let { result ->
            if (result.success) result
            else openUrl("https://www.google.com/maps/search/?api=1&query=$encoded")
        }
    }

    private fun playMedia(query: String?): StepOutcome {
        val q = query?.trim().orEmpty()
        if (q.isBlank()) {
            return dispatchMediaKey("play_pause")
        }
        val encoded = URLEncoder.encode(q, "UTF-8")
        val mediaIntent = Intent(MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH).apply {
            putExtra(android.app.SearchManager.QUERY, q)
        }
        val attempt = launchSafe(mediaIntent, "Play · $q", "Searching media for \"$q\".")
        return if (attempt.success) attempt
        else launchSafe(
            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=$encoded")),
            "YouTube · $q",
            "Opened YouTube search for \"$q\"."
        )
    }

    private fun dispatchMediaKey(command: String?): StepOutcome {
        val am = audioManager ?: return StepOutcome("Media", false, "Audio service unavailable.")
        val (keyCode, label) = when (command?.lowercase()) {
            "play" -> KeyEvent.KEYCODE_MEDIA_PLAY to "Play"
            "pause" -> KeyEvent.KEYCODE_MEDIA_PAUSE to "Pause"
            "next", "skip" -> KeyEvent.KEYCODE_MEDIA_NEXT to "Next Track"
            "previous", "prev", "back" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS to "Previous Track"
            "stop" -> KeyEvent.KEYCODE_MEDIA_STOP to "Stop"
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE to "Play / Pause"
        }
        return try {
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, keyCode))
            am.dispatchMediaKeyEvent(KeyEvent(KeyEvent.ACTION_UP, keyCode))
            StepOutcome("Media · $label", true, "Sent media command: $label.")
        } catch (e: Exception) {
            StepOutcome("Media", false, e.localizedMessage ?: "Couldn't send media key.")
        }
    }

    private fun addCalendarEvent(title: String?, notes: String?): StepOutcome {
        val eventTitle = title?.ifBlank { "New Event" } ?: "New Event"
        val intent = Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, eventTitle)
            if (!notes.isNullOrBlank()) {
                putExtra(CalendarContract.Events.DESCRIPTION, notes)
            }
        }
        return launchSafe(intent, "Calendar", "Opened Calendar to save \"$eventTitle\".")
    }

    private fun launchSafe(intent: Intent, label: String, successMsg: String): StepOutcome {
        return try {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                appContext.startActivity(intent)
            } else {
                appContext.startActivity(intent)
            }
            StepOutcome(label, true, successMsg)
        } catch (e: Exception) {
            Log.w(TAG, "No handler for intent $intent", e)
            StepOutcome(label, false, "No compatible app found for $label on this device.")
        }
    }

    private fun formatDuration(totalSeconds: Int): String {
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return buildString {
            if (hours > 0) append("${hours}h ")
            if (minutes > 0) append("${minutes}m ")
            if (seconds > 0 || isEmpty()) append("${seconds}s")
        }.trim()
    }
}
