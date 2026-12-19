package com.example.ai

import android.util.Log
import com.example.data.model.DeviceSnapshot
import com.example.data.model.VoiceActionParams
import com.example.data.model.VoiceActionType
import com.example.data.model.VoiceCommandPlan
import com.example.data.model.VoiceSubAction
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiCommandParser"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class GeminiCommandParser {

    private val actionNames: List<String> = VoiceActionType.entries.map { it.name }

    private val paramsSchema = Schema.obj(
        properties = mapOf(
            "target" to Schema.string(description = "App name, routine name, note title, or target label", nullable = true),
            "message" to Schema.string(description = "SMS body, email body, note content, clipboard text, or share text", nullable = true),
            "title" to Schema.string(description = "Alarm label, timer label, email subject, calendar event title, or note title", nullable = true),
            "url" to Schema.string(description = "Full https URL when opening a website", nullable = true),
            "durationSeconds" to Schema.integer(description = "Timer duration in total seconds (e.g., 5 minutes = 300)", nullable = true),
            "hour" to Schema.integer(description = "24-hour clock hour 0-23 for alarm", nullable = true),
            "minute" to Schema.integer(description = "Clock minute 0-59 for alarm", nullable = true),
            "volumePercent" to Schema.integer(description = "Target volume percentage 0-100 if user specifies a level", nullable = true),
            "stream" to Schema.string(description = "Volume stream: media, ring, alarm, or notification", nullable = true),
            "direction" to Schema.string(description = "Volume direction: up, down, mute, unmute, max, or set", nullable = true),
            "query" to Schema.string(description = "Search query for web search, maps, or media playback", nullable = true),
            "contactOrNumber" to Schema.string(description = "Phone number, email address, or recipient name", nullable = true),
            "settingType" to Schema.string(description = "wifi, bluetooth, display, sound, battery, location, airplane, notifications, apps, security, date, accessibility, main", nullable = true),
            "mediaCommand" to Schema.string(description = "play_pause, play, pause, next, previous, stop", nullable = true)
        ),
        optionalProperties = listOf(
            "target", "message", "title", "url", "durationSeconds", "hour", "minute",
            "volumePercent", "stream", "direction", "query", "contactOrNumber",
            "settingType", "mediaCommand"
        )
    )

    private val subActionSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(values = actionNames, description = "Executable sub-action type"),
            "summary" to Schema.string(description = "Short 2-5 word step description"),
            "params" to paramsSchema
        ),
        optionalProperties = listOf("params")
    )

    private val commandPlanSchema = Schema.obj(
        properties = mapOf(
            "action" to Schema.enumeration(
                values = actionNames,
                description = "Primary Android action to perform"
            ),
            "badge" to Schema.string(
                description = "Short crisp status pill label, e.g. 'Flashlight · ON' or 'Timer · 5m 00s'"
            ),
            "spokenResponse" to Schema.string(
                description = "Natural, concise spoken reply (1-2 short sentences max) confirming the action or answering the question"
            ),
            "params" to paramsSchema,
            "subActions" to Schema.array(
                items = subActionSchema,
                description = "Only populated when action is RUN_MACRO to chain multiple real actions in order"
            )
        ),
        optionalProperties = listOf("params", "subActions")
    )

    private val systemPrompt = content {
        text(
            """
            You are VoicePilot, a fast, precise Android voice-control assistant.
            Your job is to convert ANY natural spoken user utterance into a real Android device action plan as JSON.

            Rules:
            1. Always pick the most helpful real device action from the enum.
            2. If the user asks for TWO OR MORE phone actions in one sentence (e.g., "turn on flashlight and set a 2 minute timer", "mute volume and open YouTube"), set action to RUN_MACRO and list each step in subActions in order.
            3. Use exact fields:
               - Timer: SET_TIMER with durationSeconds (e.g. "5 minutes" -> 300, "90 seconds" -> 90, "1 hour" -> 3600) and optional title.
               - Alarm: SET_ALARM with 24-hour hour (0-23), minute (0-59), optional title.
               - Volume: ADJUST_VOLUME with stream (media|ring|alarm|notification) and direction (up|down|mute|unmute|max|set) and optional volumePercent (0-100).
               - Ringer: SET_RINGER_MODE with direction (silent|vibrate|normal).
               - Flashlight: FLASHLIGHT_ON, FLASHLIGHT_OFF, or FLASHLIGHT_TOGGLE.
               - Settings: OPEN_SETTINGS with settingType (wifi|bluetooth|display|sound|battery|location|airplane|notifications|apps|security|date|accessibility|main).
               - App Launch: OPEN_APP with target (e.g., YouTube, Chrome, Maps, Camera, Gmail, Spotify, Clock, Calendar, Messages, Phone, Contacts, Calculator, Photos, Play Store, Files, WhatsApp, Settings).
               - Phone call: MAKE_CALL with contactOrNumber (phone number if given, or name).
               - SMS: SEND_SMS with contactOrNumber and message.
               - Email: SEND_EMAIL with contactOrNumber, title (subject), and message.
               - Web search: WEB_SEARCH with query.
               - Open URL: OPEN_URL with https url.
               - Maps/Directions: MAP_SEARCH with query.
               - Music/Video search: PLAY_MEDIA with query.
               - Media playback keys: MEDIA_CONTROL with mediaCommand (play_pause|play|pause|next|previous|stop).
               - Calendar event: ADD_CALENDAR_EVENT with title and optional message.
               - Save a note: CREATE_NOTE with title and message.
               - Copy to clipboard: CLIPBOARD_COPY with message.
               - Share text: SHARE_TEXT with message.
               - Camera/Photo: TAKE_PHOTO.
               - Device info: CHECK_BATTERY, CHECK_TIME_DATE, or DEVICE_STATUS.
               - General question, math, trivia, translation, chat, joke, advice: ANSWER_ONLY with a crisp, helpful spokenResponse (1-2 sentences).
            4. Keep spokenResponse concise, friendly, and ready to be read aloud by TextToSpeech (no markdown, no emojis).
            5. Keep badge short (max 4 words).
            """.trimIndent()
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = commandPlanSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun parseCommand(
        utterance: String,
        snapshot: DeviceSnapshot
    ): VoiceCommandPlan {
        val cleanUtterance = utterance.trim()
        val prompt = """
            Current device context:
            - Time: ${snapshot.formattedTime}
            - Date: ${snapshot.formattedDate}
            - Battery: ${snapshot.batteryPercent}% (${if (snapshot.isCharging) "charging" else "not charging"})
            - Media volume: ${snapshot.mediaVolumePercent}%
            - Ringer mode: ${snapshot.ringerModeLabel}
            - Flashlight: ${if (snapshot.isTorchOn) "ON" else "OFF"} (available: ${snapshot.isTorchAvailable})

            User utterance: "$cleanUtterance"
        """.trimIndent()

        val jsonText = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (jsonText.isBlank()) {
            throw IllegalStateException("AI returned an empty command plan.")
        }

        return parsePlanJson(cleanUtterance, jsonText)
    }

    private fun parsePlanJson(transcript: String, jsonText: String): VoiceCommandPlan {
        val root = JSONObject(jsonText)
        val action = VoiceActionType.fromRaw(root.optString("action", "ANSWER_ONLY"))
        val badge = root.optString("badge").ifBlank { action.label }
        val spokenResponse = root.optString("spokenResponse").ifBlank { "Done." }
        val params = root.optJSONObject("params")?.let(::parseParams) ?: VoiceActionParams()

        val subActions = mutableListOf<VoiceSubAction>()
        val subArray = root.optJSONArray("subActions")
        if (subArray != null) {
            for (i in 0 until subArray.length()) {
                val obj = subArray.optJSONObject(i) ?: continue
                val subType = VoiceActionType.fromRaw(obj.optString("action", "ANSWER_ONLY"))
                val summary = obj.optString("summary", subType.label)
                val subParams = obj.optJSONObject("params")?.let(::parseParams) ?: VoiceActionParams()
                subActions.add(VoiceSubAction(action = subType, summary = summary, params = subParams))
            }
        }

        return VoiceCommandPlan(
            transcript = transcript,
            action = action,
            badge = badge,
            spokenResponse = spokenResponse,
            params = params,
            subActions = subActions
        )
    }

    private fun parseParams(obj: JSONObject): VoiceActionParams {
        fun optStr(key: String): String? {
            if (!obj.has(key) || obj.isNull(key)) return null
            return obj.optString(key).takeIf { it.isNotBlank() && it != "null" }
        }
        fun optIntOrNull(key: String): Int? {
            if (!obj.has(key) || obj.isNull(key)) return null
            return runCatching { obj.getInt(key) }.getOrNull()
        }

        return VoiceActionParams(
            target = optStr("target"),
            message = optStr("message"),
            title = optStr("title"),
            url = optStr("url"),
            durationSeconds = optIntOrNull("durationSeconds"),
            hour = optIntOrNull("hour"),
            minute = optIntOrNull("minute"),
            volumePercent = optIntOrNull("volumePercent"),
            stream = optStr("stream"),
            direction = optStr("direction"),
            query = optStr("query"),
            contactOrNumber = optStr("contactOrNumber"),
            settingType = optStr("settingType"),
            mediaCommand = optStr("mediaCommand")
        )
    }
}
