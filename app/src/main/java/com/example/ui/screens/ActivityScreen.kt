package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CommandLogEntity
import com.example.data.model.VoiceActionType
import com.example.ui.ActivityFilter
import com.example.ui.components.ActionBadgePill
import com.example.ui.components.formatTimestampShort

@Composable
fun ActivityScreen(
    logs: List<CommandLogEntity>,
    searchQuery: String,
    selectedFilter: ActivityFilter,
    onSearchChange: (String) -> Unit,
    onFilterChange: (ActivityFilter) -> Unit,
    onRerun: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val filteredLogs by remember(logs, searchQuery, selectedFilter) {
        derivedStateOf {
            logs.filter { log ->
                val matchesFilter = when (selectedFilter) {
                    ActivityFilter.ALL -> true
                    ActivityFilter.ACTIONS -> log.success && log.actionName != VoiceActionType.ANSWER_ONLY.name
                    ActivityFilter.ANSWERS -> log.actionName == VoiceActionType.ANSWER_ONLY.name
                    ActivityFilter.FAILED -> !log.success
                }
                val q = searchQuery.trim().lowercase()
                val matchesSearch = q.isEmpty() ||
                    log.transcript.lowercase().contains(q) ||
                    log.detailMessage.lowercase().contains(q) ||
                    log.badge.lowercase().contains(q)
                matchesFilter && matchesSearch
            }
        }
    }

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
                text = stringResource(R.string.nav_activity),
                style = MaterialTheme.typography.headlineLarge
            )
            Text(
                text = "${logs.size} voice commands logged",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, bottom = 12.dp)
            )

            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(stringResource(R.string.search_history_placeholder)) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_clear_input))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("activity_search_input")
            )

            LazyRow(
                modifier = Modifier.padding(vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filters = listOf(
                    ActivityFilter.ALL to R.string.filter_all,
                    ActivityFilter.ACTIONS to R.string.filter_actions,
                    ActivityFilter.ANSWERS to R.string.filter_answers,
                    ActivityFilter.FAILED to R.string.filter_failed
                )
                items(filters) { (filter, labelRes) ->
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { onFilterChange(filter) },
                        label = { Text(stringResource(labelRes)) },
                        modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                    )
                }
            }

            if (filteredLogs.isEmpty()) {
                EmptyPlaceholder(
                    icon = Icons.Rounded.History,
                    title = stringResource(R.string.empty_activity_title),
                    body = stringResource(R.string.empty_activity_body)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filteredLogs, key = { it.id }) { log ->
                        ActivityLogCard(
                            log = log,
                            onRerun = { onRerun(log.transcript) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActivityLogCard(
    log: CommandLogEntity,
    onRerun: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("activity_log_card_${log.id}")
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
                ActionBadgePill(
                    label = log.badge,
                    actionName = log.actionName,
                    success = log.success
                )
                Text(
                    text = formatTimestampShort(log.timestampMs),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Text(
                text = "“${log.transcript}”",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = log.detailMessage,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(
                    onClick = onRerun,
                    modifier = Modifier.testTag("activity_rerun_${log.id}")
                ) {
                    Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(stringResource(R.string.rerun))
                }
            }
        }
    }
}
