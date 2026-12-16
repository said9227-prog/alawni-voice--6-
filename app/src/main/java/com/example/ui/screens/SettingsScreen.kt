package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.AppSettings
import com.example.ui.components.AlawniCard
import com.example.ui.components.SectionTitle
import com.example.ui.theme.SkyBlueAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    storageLocation: String,
    onCpuThreadsChange: (Int) -> Unit,
    onAutoUnloadSecondsChange: (Int) -> Unit,
    onSilenceAutoStopChange: (Boolean) -> Unit,
    onSaveHistoryChange: (Boolean) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionTitle(
                title = "Settings",
                subtitle = "Tuned for MediaTek MT6765 (ARM64) thermal & battery efficiency"
            )
        }

        item {
            AlawniCard {
                Text("CPU Thread Limit (Moonshine Tiny)", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Recommended: 2 threads to balance speed and heat on MT6765. Never assumes GPU acceleration.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(1, 2, 3, 4).forEach { count ->
                        FilterChip(
                            selected = settings.cpuThreads == count,
                            onClick = { onCpuThreadsChange(count) },
                            label = { Text("$count ${if (count == 1) "Thread" else "Threads"}") },
                            modifier = Modifier.testTag("cpu_threads_$count")
                        )
                    }
                }
            }
        }

        item {
            AlawniCard {
                Text("Auto-Unload Model After Inactivity", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Releases ONNX Runtime memory automatically when idle to preserve 6GB system RAM.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(30, 60, 90, 180, 300).forEach { sec ->
                        FilterChip(
                            selected = settings.autoUnloadSeconds == sec,
                            onClick = { onAutoUnloadSecondsChange(sec) },
                            label = { Text("${sec}s") },
                            modifier = Modifier.testTag("auto_unload_$sec")
                        )
                    }
                }
            }
        }

        item {
            AlawniCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Silence Auto-Stop", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Stop microphone automatically 1.5s after you finish speaking (or tap orb again anytime)",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.silenceAutoStop,
                        onCheckedChange = onSilenceAutoStopChange,
                        modifier = Modifier.testTag("toggle_silence_auto_stop")
                    )
                }
            }
        }

        item {
            AlawniCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Save Local Command History", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "Log recognized text and execution outcome locally. Audio is never stored.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = settings.saveHistoryEnabled,
                        onCheckedChange = onSaveHistoryChange,
                        modifier = Modifier.testTag("settings_toggle_save_history")
                    )
                }
            }
        }

        item {
            AlawniCard {
                Text("Active Model Storage Path", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = storageLocation,
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyBlueAccent
                )
            }
        }
    }
}
