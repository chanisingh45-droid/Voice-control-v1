package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.RoutineEntity
import com.example.data.local.VoiceNoteEntity
import com.example.data.model.RoutineStepSpec
import com.example.data.model.VoiceActionType
import com.example.ui.components.formatTimestampShort
import com.example.ui.theme.AmberThinking
import com.example.ui.theme.CoralError
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.SkyPulse

private data class StepPreset(
    val label: String,
    val spec: RoutineStepSpec
)

private val ROUTINE_STEP_PRESETS = listOf(
    StepPreset("Flashlight ON", RoutineStepSpec(VoiceActionType.FLASHLIGHT_ON, "Flashlight ON")),
    StepPreset("Flashlight OFF", RoutineStepSpec(VoiceActionType.FLASHLIGHT_OFF, "Flashlight OFF")),
    StepPreset("Volume 50%", RoutineStepSpec(VoiceActionType.ADJUST_VOLUME, "Media volume 50%", target = "media", value = "50")),
    StepPreset("Mute media", RoutineStepSpec(VoiceActionType.ADJUST_VOLUME, "Mute media volume", target = "media", value = "0")),
    StepPreset("Timer 5 min", RoutineStepSpec(VoiceActionType.SET_TIMER, "5-minute timer", target = "Routine timer", value = "300")),
    StepPreset("Alarm 7 AM", RoutineStepSpec(VoiceActionType.SET_ALARM, "Alarm at 7:00 AM", target = "Alarm", value = "7:00")),
    StepPreset("Battery check", RoutineStepSpec(VoiceActionType.CHECK_BATTERY, "Read battery level")),
    StepPreset("Read time", RoutineStepSpec(VoiceActionType.CHECK_TIME_DATE, "Read time & date")),
    StepPreset("Status check", RoutineStepSpec(VoiceActionType.DEVICE_STATUS, "Device status report")),
    StepPreset("Open Wi-Fi", RoutineStepSpec(VoiceActionType.OPEN_SETTINGS, "Open Wi-Fi settings", target = "wifi"))
)

private fun routineIcon(key: String): ImageVector = when (key) {
    "sunny" -> Icons.Rounded.WbSunny
    "night" -> Icons.Rounded.Bedtime
    "timer" -> Icons.Rounded.Timer
    "shield" -> Icons.Rounded.Shield
    else -> Icons.Rounded.Bolt
}

private fun routineAccent(key: String): Color = when (key) {
    "sunny" -> AmberThinking
    "night" -> SkyPulse
    "timer" -> EmeraldSuccess
    "shield" -> ElectricCyan
    else -> ElectricCyan
}

@Composable
fun RoutinesScreen(
    selectedTab: Int,
    routines: List<RoutineEntity>,
    notes: List<VoiceNoteEntity>,
    parseSteps: (String) -> List<RoutineStepSpec>,
    onSelectTab: (Int) -> Unit,
    onRunRoutine: (RoutineEntity) -> Unit,
    onToggleRoutine: (RoutineEntity) -> Unit,
    onDeleteRoutine: (Long) -> Unit,
    onCreateRoutine: (String, String, String, String, List<RoutineStepSpec>) -> Unit,
    onAddNote: (String, String) -> Unit,
    onDeleteNote: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showCreateRoutineSheet by remember { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 640.dp)
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp)
                .padding(top = 14.dp)
        ) {
            Text(
                text = if (selectedTab == 0) stringResource(R.string.nav_routines) else stringResource(R.string.tab_notes),
                style = MaterialTheme.typography.headlineLarge
            )
            Text(
                text = if (selectedTab == 0) "One phrase runs multiple real phone actions" else "Dictated notes saved on your device",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 14.dp)
            )

            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp)
            ) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { onSelectTab(0) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("tab_routines_button")
                ) {
                    Text("${stringResource(R.string.tab_routines)} (${routines.size})")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { onSelectTab(1) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("tab_notes_button")
                ) {
                    Text("${stringResource(R.string.tab_notes)} (${notes.size})")
                }
            }

            if (selectedTab == 0) {
                if (routines.isEmpty()) {
                    EmptyPlaceholder(
                        icon = Icons.Rounded.Bolt,
                        title = stringResource(R.string.empty_routines_title),
                        body = stringResource(R.string.empty_routines_body)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(routines, key = { it.id }) { routine ->
                            RoutineCard(
                                routine = routine,
                                steps = parseSteps(routine.stepsJson),
                                onRun = { onRunRoutine(routine) },
                                onToggle = { onToggleRoutine(routine) },
                                onDelete = { onDeleteRoutine(routine.id) }
                            )
                        }
                    }
                }
            } else {
                if (notes.isEmpty()) {
                    EmptyPlaceholder(
                        icon = Icons.Rounded.EditNote,
                        title = stringResource(R.string.empty_notes_title),
                        body = stringResource(R.string.empty_notes_body)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 96.dp)
                    ) {
                        items(notes, key = { it.id }) { note ->
                            NoteCard(
                                note = note,
                                onCopy = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                    cm?.setPrimaryClip(ClipData.newPlainText(note.title, note.content))
                                },
                                onShare = {
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, note.title)
                                        putExtra(Intent.EXTRA_TEXT, note.content)
                                    }
                                    context.startActivity(Intent.createChooser(share, "Share note"))
                                },
                                onDelete = { onDeleteNote(note.id) }
                            )
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                if (selectedTab == 0) showCreateRoutineSheet = true else showAddNoteDialog = true
            },
            containerColor = ElectricCyan,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag(if (selectedTab == 0) "fab_new_routine" else "fab_new_note")
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = if (selectedTab == 0) stringResource(R.string.new_routine) else stringResource(R.string.new_note)
            )
        }
    }

    if (showCreateRoutineSheet) {
        CreateRoutineSheet(
            onSave = { name, trigger, description, iconKey, steps ->
                onCreateRoutine(name, trigger, description, iconKey, steps)
                showCreateRoutineSheet = false
            },
            onDismiss = { showCreateRoutineSheet = false }
        )
    }

    if (showAddNoteDialog) {
        AddNoteDialog(
            onSave = { title, content ->
                onAddNote(title, content)
                showAddNoteDialog = false
            },
            onDismiss = { showAddNoteDialog = false }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RoutineCard(
    routine: RoutineEntity,
    steps: List<RoutineStepSpec>,
    onRun: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = routineAccent(routine.iconKey)
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("routine_card_${routine.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = routineIcon(routine.iconKey),
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(routine.name, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = "Say “${routine.triggerPhrase}”",
                        style = MaterialTheme.typography.labelMedium,
                        color = accent
                    )
                }
                Switch(
                    checked = routine.enabled,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier.testTag("routine_toggle_${routine.id}")
                )
            }

            if (routine.description.isNotBlank()) {
                Text(
                    text = routine.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                steps.forEach { step ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = step.summary,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = routine.lastRunMs?.let { "Last run ${formatTimestampShort(it)}" } ?: "Never run",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("routine_delete_${routine.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.cd_delete_item),
                            tint = CoralError.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Button(
                        onClick = onRun,
                        modifier = Modifier.testTag("routine_run_${routine.id}")
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.run_now))
                    }
                }
            }
        }
    }
}

@Composable
private fun NoteCard(
    note: VoiceNoteEntity,
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("note_card_${note.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = note.title,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = formatTimestampShort(note.createdAtMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = note.content,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                IconButton(onClick = onCopy) {
                    Icon(Icons.Rounded.ContentCopy, contentDescription = stringResource(R.string.cd_copy_text), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onShare) {
                    Icon(Icons.Rounded.Share, contentDescription = stringResource(R.string.cd_share_text), modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = stringResource(R.string.cd_delete_item), tint = CoralError, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun CreateRoutineSheet(
    onSave: (String, String, String, String, List<RoutineStepSpec>) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf("") }
    var trigger by remember { mutableStateOf("") }
    var iconKey by remember { mutableStateOf("bolt") }
    val selectedSteps = remember { mutableStateListOf<RoutineStepSpec>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(stringResource(R.string.new_routine), style = MaterialTheme.typography.headlineMedium)

            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Routine name") },
                placeholder = { Text("e.g. Movie Night") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_name_input")
            )

            OutlinedTextField(
                value = trigger,
                onValueChange = { trigger = it },
                label = { Text("Spoken trigger phrase") },
                placeholder = { Text("e.g. movie time") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("routine_trigger_input")
            )

            Text("Icon style", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("bolt", "sunny", "night", "timer", "shield").forEach { key ->
                    val selected = iconKey == key
                    val accent = routineAccent(key)
                    Surface(
                        onClick = { iconKey = key },
                        shape = CircleShape,
                        color = if (selected) accent.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant,
                        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) accent else MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Box(modifier = Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                            Icon(routineIcon(key), contentDescription = key, tint = if (selected) accent else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }

            Text(
                "Pick actions to run (${selectedSteps.size} selected)",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ROUTINE_STEP_PRESETS.forEach { preset ->
                    val isSelected = selectedSteps.any { it.summary == preset.spec.summary }
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            if (isSelected) {
                                selectedSteps.removeAll { it.summary == preset.spec.summary }
                            } else {
                                selectedSteps.add(preset.spec)
                            }
                        },
                        label = { Text(preset.label) }
                    )
                }
            }

            Spacer(Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.cancel_button))
                }
                Button(
                    onClick = {
                        val desc = selectedSteps.joinToString(", ") { it.summary }
                        onSave(name, trigger, desc, iconKey, selectedSteps.toList())
                    },
                    enabled = name.isNotBlank() && trigger.isNotBlank() && selectedSteps.isNotEmpty(),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("save_routine_button")
                ) {
                    Text(stringResource(R.string.save))
                }
            }
        }
    }
}

@Composable
private fun AddNoteDialog(
    onSave: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.new_note)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = { Text("Note") },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("note_content_input")
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(title, content) },
                enabled = content.isNotBlank(),
                modifier = Modifier.testTag("save_note_button")
            ) {
                Text(stringResource(R.string.save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.cancel_button))
            }
        }
    )
}

@Composable
fun EmptyPlaceholder(
    icon: ImageVector,
    title: String,
    body: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp, horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(ElectricCyan.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = ElectricCyan,
                modifier = Modifier.size(30.dp)
            )
        }
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
