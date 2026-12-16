package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.performance.PerformanceSnapshot
import com.example.speech.ModelInstallStatus
import com.example.ui.components.AlawniCard
import com.example.ui.components.MetricCell
import com.example.ui.components.SectionTitle
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SkyBlueAccent
import kotlinx.coroutines.delay

@Composable
fun PerformanceMonitorScreen(
    snapshot: PerformanceSnapshot,
    modelStatus: ModelInstallStatus,
    onRefresh: () -> Unit,
    onUnloadModel: () -> Unit
) {
    LaunchedEffect(Unit) {
        while (true) {
            onRefresh()
            delay(2_000L)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionTitle(
                title = "Performance Monitor",
                subtitle = "Live Android MemoryInfo, Process CPU, and Moonshine Tiny inference timings"
            )
        }

        item {
            AlawniCard {
                Text("Device & App Resources", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCell(
                        label = "App RAM (PSS)",
                        value = "${String.format("%.1f", snapshot.appPssMb)} MB",
                        accent = EmeraldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = "System RAM",
                        value = "${snapshot.systemUsedRamMb} / ${snapshot.systemTotalRamMb} MB",
                        accent = SkyBlueAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCell(
                        label = "App CPU Usage",
                        value = "${String.format("%.1f", snapshot.cpuUsagePercent)}%",
                        accent = EmeraldPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = "CPU Cores",
                        value = "${snapshot.availableProcessors} cores",
                        accent = SkyBlueAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            AlawniCard {
                Text("Moonshine Tiny Latency", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCell(
                        label = "Model Load Time",
                        value = if (snapshot.modelLoadTimeMs > 0) "${snapshot.modelLoadTimeMs} ms" else "—",
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = "Recognition Time",
                        value = if (snapshot.recognitionTimeMs > 0) "${snapshot.recognitionTimeMs} ms" else "—",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    MetricCell(
                        label = "Audio Processing",
                        value = if (snapshot.audioProcessingTimeMs > 0) "${snapshot.audioProcessingTimeMs} ms" else "—",
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = "Engine State",
                        value = if (modelStatus == ModelInstallStatus.READY_LOADED) "Loaded (CPU)" else "Unloaded (0 MB)",
                        accent = if (modelStatus == ModelInstallStatus.READY_LOADED) EmeraldPrimary else SkyBlueAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = onRefresh,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("refresh_performance_button")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sample Now")
                    }
                    Button(
                        onClick = onUnloadModel,
                        enabled = modelStatus == ModelInstallStatus.READY_LOADED,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("unload_model_button")
                    ) {
                        Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Unload Model")
                    }
                }
            }
        }
    }
}
