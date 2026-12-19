package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Launch
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AppPreferences
import com.example.data.model.VoiceActionType
import com.example.data.model.VoiceCommandPlan
import com.example.ui.theme.AmberThinking
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SkyPulse
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun iconForAction(actionName: String): ImageVector {
    return when (runCatching { VoiceActionType.valueOf(actionName) }.getOrNull()) {
        VoiceActionType.FLASHLIGHT_ON,
        VoiceActionType.FLASHLIGHT_OFF,
        VoiceActionType.FLASHLIGHT_TOGGLE -> Icons.Rounded.FlashlightOn
        VoiceActionType.SET_TIMER -> Icons.Rounded.Timer
        VoiceActionType.SET_ALARM, VoiceActionType.SHOW_ALARMS -> Icons.Rounded.Alarm
        VoiceActionType.ADJUST_VOLUME, VoiceActionType.SET_RINGER_MODE -> Icons.Rounded.VolumeUp
        VoiceActionType.OPEN_SETTINGS -> Icons.Rounded.Settings
        VoiceActionType.OPEN_APP -> Icons.Rounded.Launch
        VoiceActionType.MAKE_CALL -> Icons.Rounded.Call
        VoiceActionType.SEND_SMS, VoiceActionType.SEND_EMAIL -> Icons.Rounded.Sms
        VoiceActionType.WEB_SEARCH, VoiceActionType.OPEN_URL -> Icons.Rounded.Search
        VoiceActionType.MAP_SEARCH -> Icons.Rounded.Map
        VoiceActionType.PLAY_MEDIA, VoiceActionType.MEDIA_CONTROL -> Icons.Rounded.MusicNote
        VoiceActionType.CREATE_NOTE, VoiceActionType.ADD_CALENDAR_EVENT -> Icons.Rounded.EditNote
        VoiceActionType.CHECK_BATTERY, VoiceActionType.DEVICE_STATUS -> Icons.Rounded.BatteryChargingFull
        VoiceActionType.CHECK_TIME_DATE -> Icons.Rounded.Schedule
        VoiceActionType.RUN_MACRO -> Icons.Rounded.Bolt
        VoiceActionType.ANSWER_ONLY -> Icons.Rounded.AutoAwesome
        else -> Icons.Rounded.ErrorOutline
    }
}

@Composable
fun ActionBadgePill(
    label: String,
    actionName: String,
    success: Boolean,
    modifier: Modifier = Modifier
) {
    val accent = when {
        !success -> CoralError
        actionName == VoiceActionType.ANSWER_ONLY.name -> SkyPulse
        actionName == VoiceActionType.RUN_MACRO.name -> AmberThinking
        else -> EmeraldSuccess
    }
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = if (success) iconForAction(actionName) else Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = label.uppercase(Locale.getDefault()),
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1
            )
        }
    }
}

@Composable
fun SensitiveActionDialog(
    plan: VoiceCommandPlan,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = iconForAction(plan.action.name),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = stringResource(R.string.confirm_action_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = plan.badge,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = plan.spokenResponse,
                    style = MaterialTheme.typography.bodyLarge
                )
                val targetInfo = listOfNotNull(
                    plan.params.contactOrNumber?.let { "To: $it" },
                    plan.params.title?.let { "Subject: $it" },
                    plan.params.message?.let { "Message: \"$it\"" }
                ).joinToString("\n")
                if (targetInfo.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = targetInfo,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_sensitive_action_button")
            ) {
                Text(stringResource(R.string.confirm_button))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_sensitive_action_button")
            ) {
                Text(stringResource(R.string.cancel_button))
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsBottomSheet(
    preferences: AppPreferences,
    onUpdatePreference: ((AppPreferences) -> AppPreferences) -> Unit,
    onTestVoice: () -> Unit,
    onClearHistory: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineMedium,
                modifier = Modifier.padding(bottom = 6.dp)
            )

            SettingToggleRow(
                icon = Icons.Rounded.RecordVoiceOver,
                title = stringResource(R.string.setting_speak_replies),
                subtitle = stringResource(R.string.setting_speak_replies_desc),
                checked = preferences.speakReplies,
                tag = "toggle_speak_replies",
                onCheckedChange = { checked ->
                    onUpdatePreference { it.copy(speakReplies = checked) }
                }
            )
            SettingToggleRow(
                icon = Icons.Rounded.GraphicEq,
                title = stringResource(R.string.setting_auto_listen),
                subtitle = stringResource(R.string.setting_auto_listen_desc),
                checked = preferences.autoListenLoop,
                tag = "toggle_auto_listen",
                onCheckedChange = { checked ->
                    onUpdatePreference { it.copy(autoListenLoop = checked) }
                }
            )
            SettingToggleRow(
                icon = Icons.Rounded.CheckCircle,
                title = stringResource(R.string.setting_confirm_sensitive),
                subtitle = stringResource(R.string.setting_confirm_sensitive_desc),
                checked = preferences.confirmSensitive,
                tag = "toggle_confirm_sensitive",
                onCheckedChange = { checked ->
                    onUpdatePreference { it.copy(confirmSensitive = checked) }
                }
            )
            SettingToggleRow(
                icon = Icons.Rounded.Vibration,
                title = stringResource(R.string.setting_haptics),
                subtitle = stringResource(R.string.setting_haptics_desc),
                checked = preferences.hapticsEnabled,
                tag = "toggle_haptics",
                onCheckedChange = { checked ->
                    onUpdatePreference { it.copy(hapticsEnabled = checked) }
                }
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 8.dp),
                color = MaterialTheme.colorScheme.outlineVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = onTestVoice,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("test_voice_button")
                ) {
                    Icon(Icons.Rounded.VolumeUp, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.test_voice))
                }
                OutlinedButton(
                    onClick = {
                        onClearHistory()
                        onDismiss()
                    },
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = CoralError),
                    border = BorderStroke(1.dp, CoralError.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("clear_history_button")
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Clear Logs")
                }
            }

            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun SettingToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    tag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(tag)
            )
        }
    }
}

fun formatTimestampShort(timestampMs: Long): String {
    val diff = System.currentTimeMillis() - timestampMs
    return when {
        diff < 60_000L -> "Just now"
        diff < 3_600_000L -> "${diff / 60_000L}m ago"
        diff < 86_400_000L -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(timestampMs))
        else -> SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(timestampMs))
    }
}
