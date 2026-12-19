package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Loop
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.DeviceSnapshot
import com.example.data.model.ExecutionResult
import com.example.data.model.OrbState
import com.example.ui.VoicePilotUiState
import com.example.ui.components.ActionBadgePill
import com.example.ui.components.VoiceOrb
import com.example.ui.theme.AmberThinking
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SkyPulse

private data class QuickSuggestion(val label: String, val command: String)

private val QUICK_SUGGESTIONS = listOf(
    QuickSuggestion("Flashlight on", "Turn on the flashlight"),
    QuickSuggestion("Timer 5 min", "Set a timer for 5 minutes"),
    QuickSuggestion("Battery status", "What is my battery level?"),
    QuickSuggestion("Open YouTube", "Open YouTube"),
    QuickSuggestion("Good morning", "Good morning"),
    QuickSuggestion("Wi-Fi settings", "Open Wi-Fi settings"),
    QuickSuggestion("Volume 50%", "Set media volume to 50 percent"),
    QuickSuggestion("Take a note", "Take a note to pick up groceries"),
    QuickSuggestion("Tell me a joke", "Tell me a short clean joke")
)

@Composable
fun ControlScreen(
    state: VoicePilotUiState,
    rmsLevel: Float,
    partialText: String,
    autoListenEnabled: Boolean,
    onOrbClick: () -> Unit,
    onRequestMicPermission: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleAutoListen: () -> Unit,
    onToggleTorch: () -> Unit,
    onToggleMute: () -> Unit,
    onSetVolumePercent: (Int) -> Unit,
    onQuickInputChange: (String) -> Unit,
    onSubmitCommand: (String?) -> Unit,
    onDismissError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showVolumeSlider by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF0A1424),
                        MaterialTheme.colorScheme.background,
                        MaterialTheme.colorScheme.background
                    )
                )
            )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
        ) {
            // Scrollable command deck content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp)
                    .padding(top = 12.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(listOf(ElectricCyan, SkyPulse))
                                )
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.app_name),
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = stringResource(R.string.tagline),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        // Hands-free loop indicator chip
                        Surface(
                            onClick = onToggleAutoListen,
                            shape = RoundedCornerShape(999.dp),
                            color = if (autoListenEnabled) {
                                ElectricCyan.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (autoListenEnabled) ElectricCyan.copy(alpha = 0.5f)
                                else MaterialTheme.colorScheme.outlineVariant
                            ),
                            modifier = Modifier.testTag("hands_free_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Loop,
                                    contentDescription = null,
                                    tint = if (autoListenEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (autoListenEnabled) "Loop ON" else "Loop",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (autoListenEnabled) ElectricCyan else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = stringResource(R.string.cd_settings),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }

                // Live Device Controls Strip
                LiveControlsGrid(
                    snapshot = state.deviceSnapshot,
                    onToggleTorch = onToggleTorch,
                    onVolumeClick = { showVolumeSlider = !showVolumeSlider },
                    onToggleMute = onToggleMute,
                    onBatteryClick = { onSubmitCommand("What is my device status?") }
                )

                AnimatedVisibility(visible = showVolumeSlider) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    "Media Volume",
                                    style = MaterialTheme.typography.titleSmall
                                )
                                Text(
                                    "${state.deviceSnapshot.mediaVolumePercent}%",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = ElectricCyan
                                )
                            }
                            Slider(
                                value = state.deviceSnapshot.mediaVolumePercent.toFloat(),
                                onValueChange = { onSetVolumePercent(it.toInt()) },
                                valueRange = 0f..100f,
                                colors = SliderDefaults.colors(
                                    thumbColor = ElectricCyan,
                                    activeTrackColor = ElectricCyan
                                ),
                                modifier = Modifier.testTag("media_volume_slider")
                            )
                        }
                    }
                }

                // Mic Permission Notice (if not granted)
                AnimatedVisibility(visible = !state.micPermissionGranted) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = AmberThinking.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, AmberThinking.copy(alpha = 0.35f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MicOff,
                                contentDescription = null,
                                tint = AmberThinking,
                                modifier = Modifier.size(22.dp)
                            )
                            Text(
                                text = stringResource(R.string.mic_permission_needed),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = onRequestMicPermission,
                                modifier = Modifier.testTag("grant_mic_button")
                            ) {
                                Text(stringResource(R.string.grant_mic_permission))
                            }
                        }
                    }
                }

                // Centerpiece Audio-Reactive Voice Orb Stage
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val statusText = when (state.orbState) {
                        OrbState.IDLE -> stringResource(R.string.orb_idle_label)
                        OrbState.LISTENING -> stringResource(R.string.orb_listening_label)
                        OrbState.THINKING -> stringResource(R.string.orb_thinking_label)
                        OrbState.EXECUTING -> stringResource(R.string.orb_executing_label)
                        OrbState.SPEAKING -> stringResource(R.string.orb_speaking_label)
                        OrbState.ERROR -> stringResource(R.string.orb_error_label)
                    }
                    val statusColor = when (state.orbState) {
                        OrbState.IDLE -> ElectricCyan
                        OrbState.LISTENING -> SkyPulse
                        OrbState.THINKING -> AmberThinking
                        OrbState.EXECUTING -> EmeraldSuccess
                        OrbState.SPEAKING -> ElectricCyan
                        OrbState.ERROR -> CoralError
                    }

                    VoiceOrb(
                        state = state.orbState,
                        rmsLevel = rmsLevel,
                        onClick = {
                            if (!state.micPermissionGranted) {
                                onRequestMicPermission()
                            } else {
                                onOrbClick()
                            }
                        },
                        size = 200.dp
                    )

                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleLarge,
                        color = statusColor
                    )

                    val transcriptDisplay = when {
                        state.orbState == OrbState.LISTENING && partialText.isNotBlank() -> "\"$partialText\""
                        state.liveTranscript.isNotBlank() && state.orbState != OrbState.IDLE -> "\"${state.liveTranscript}\""
                        else -> stringResource(R.string.orb_idle_hint)
                    }
                    Text(
                        text = transcriptDisplay,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (state.orbState == OrbState.LISTENING && partialText.isNotBlank()) {
                            MaterialTheme.colorScheme.onBackground
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(horizontal = 20.dp)
                    )
                }

                // Error Banner
                AnimatedVisibility(
                    visible = state.errorMessage != null && state.lastResult?.success != false,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut()
                ) {
                    state.errorMessage?.let { errorMsg ->
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = CoralError.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, CoralError.copy(alpha = 0.4f)),
                            modifier = Modifier.testTag("error_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = CoralError,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = errorMsg,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = onDismissError,
                                    modifier = Modifier.testTag("dismiss_error_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.close),
                                        tint = CoralError,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // Last Executed Command Result Card
                AnimatedVisibility(
                    visible = state.lastResult != null,
                    enter = fadeIn() + slideInVertically(),
                    exit = fadeOut()
                ) {
                    state.lastResult?.let { result ->
                        LastResultCard(
                            result = result,
                            onRerun = { onSubmitCommand(result.plan.transcript) },
                            onCopy = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("VoicePilot", result.displayMessage))
                            },
                            onShare = {
                                val share = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_TEXT, result.displayMessage)
                                }
                                context.startActivity(Intent.createChooser(share, "Share reply"))
                            }
                        )
                    }
                }

                // Quick Suggestions Strip
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.try_saying),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 2.dp)
                    )
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(end = 8.dp)
                    ) {
                        items(QUICK_SUGGESTIONS) { chip ->
                            Surface(
                                onClick = { onSubmitCommand(chip.command) },
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.testTag("suggestion_chip_${chip.label.lowercase().replace(" ", "_")}")
                            ) {
                                Text(
                                    text = "“${chip.label}”",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Sleek Quick Command Text Bar docked above nav bar
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 6.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = state.quickInput,
                        onValueChange = onQuickInputChange,
                        placeholder = {
                            Text(
                                text = stringResource(R.string.quick_command_placeholder),
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { onSubmitCommand(null) }),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color.Transparent,
                            unfocusedBorderColor = Color.Transparent,
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_command_input")
                    )
                    if (state.quickInput.isNotBlank()) {
                        IconButton(
                            onClick = { onQuickInputChange("") },
                            modifier = Modifier.testTag("clear_command_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_input),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { onSubmitCommand(null) },
                        enabled = state.quickInput.isNotBlank(),
                        modifier = Modifier.testTag("send_command_button")
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(
                                    if (state.quickInput.isNotBlank()) ElectricCyan
                                    else MaterialTheme.colorScheme.surfaceVariant
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = stringResource(R.string.send_command),
                                tint = if (state.quickInput.isNotBlank()) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveControlsGrid(
    snapshot: DeviceSnapshot,
    onToggleTorch: () -> Unit,
    onVolumeClick: () -> Unit,
    onToggleMute: () -> Unit,
    onBatteryClick: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ControlTile(
            icon = if (snapshot.isTorchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
            label = stringResource(R.string.flashlight),
            value = if (!snapshot.isTorchAvailable) "N/A" else if (snapshot.isTorchOn) stringResource(R.string.on_label) else stringResource(R.string.off_label),
            active = snapshot.isTorchOn,
            onClick = onToggleTorch,
            tag = "tile_flashlight",
            modifier = Modifier.weight(1f)
        )
        ControlTile(
            icon = if (snapshot.mediaVolumePercent == 0) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
            label = stringResource(R.string.volume),
            value = "${snapshot.mediaVolumePercent}%",
            active = snapshot.mediaVolumePercent > 0,
            onClick = onVolumeClick,
            tag = "tile_volume",
            modifier = Modifier.weight(1f)
        )
        ControlTile(
            icon = if (snapshot.isCharging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryStd,
            label = stringResource(R.string.battery),
            value = "${snapshot.batteryPercent}%",
            active = snapshot.isCharging,
            accentOverride = if (snapshot.isCharging) EmeraldSuccess else null,
            onClick = onBatteryClick,
            tag = "tile_battery",
            modifier = Modifier.weight(1f)
        )
        ControlTile(
            icon = Icons.Rounded.Wifi,
            label = snapshot.networkLabel,
            value = snapshot.formattedTime.ifBlank { "--:--" },
            active = false,
            onClick = onBatteryClick,
            tag = "tile_clock",
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ControlTile(
    icon: ImageVector,
    label: String,
    value: String,
    active: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier,
    accentOverride: Color? = null
) {
    val accent = accentOverride ?: ElectricCyan
    Surface(
        onClick = onClick,
        modifier = modifier.testTag(tag),
        shape = RoundedCornerShape(16.dp),
        color = if (active) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (active) accent.copy(alpha = 0.45f) else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (active) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LastResultCard(
    result: ExecutionResult,
    onRerun: () -> Unit,
    onCopy: () -> Unit,
    onShare: () -> Unit
) {
    val accent = if (result.success) EmeraldSuccess else CoralError
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("last_result_card"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.32f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ActionBadgePill(
                    label = result.plan.badge,
                    actionName = result.plan.action.name,
                    success = result.success
                )
                Text(
                    text = "“${result.plan.transcript}”",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }

            Text(
                text = result.displayMessage,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            if (result.steps.size > 1) {
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    result.steps.forEach { step ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (step.success) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                contentDescription = null,
                                tint = if (step.success) EmeraldSuccess else CoralError,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${step.label} — ${step.detail}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onRerun,
                    modifier = Modifier.testTag("result_rerun_button")
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.rerun))
                }
                IconButton(
                    onClick = onCopy,
                    modifier = Modifier.testTag("result_copy_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = stringResource(R.string.cd_copy_text),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier.testTag("result_share_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = stringResource(R.string.cd_share_text),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
