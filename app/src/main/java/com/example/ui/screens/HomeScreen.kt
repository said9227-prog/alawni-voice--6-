package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.service.VoiceUiSnapshot
import com.example.speech.ModelInstallStatus
import com.example.ui.components.AlawniCard
import com.example.ui.components.StatusPill
import com.example.ui.navigation.AppRoute
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.SkyBlueAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
    modelStatus: ModelInstallStatus,
    isOnline: Boolean,
    voiceSnapshot: VoiceUiSnapshot,
    isFloatingRunning: Boolean,
    micTestLevel: String,
    onToggleFloating: () -> Unit,
    onTestMic: () -> Unit,
    onTestModel: () -> Unit,
    onNavigate: (AppRoute) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Header Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .background(NavyDeep)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_banner),
                    contentDescription = "ALAWNI VOICE acoustic waveform banner",
                    contentScale = ContentScale.Crop,
                    alpha = 0.48f,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(
                                    NavyDeep.copy(alpha = 0.45f),
                                    NavyDeep.copy(alpha = 0.92f)
                                )
                            )
                        )
                )
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Image(
                            painter = painterResource(id = R.drawable.img_app_icon),
                            contentDescription = "ALAWNI VOICE emblem",
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                        )
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "ALAWNI VOICE",
                                style = MaterialTheme.typography.headlineLarge,
                                color = Color.White
                            )
                            Text(
                                text = "العوني الصوتي • Offline English Assistant",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SkyBlueAccent
                            )
                        }
                    }

                    Spacer(Modifier.height(14.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val (modelLabel, modelColor) = when (modelStatus) {
                            ModelInstallStatus.READY_LOADED -> "Model Loaded (CPU)" to EmeraldPrimary
                            ModelInstallStatus.READY_UNLOADED -> "Model Ready (Idle)" to EmeraldPrimary
                            ModelInstallStatus.LOADING -> "Loading Model..." to SkyBlueAccent
                            ModelInstallStatus.DOWNLOADING -> "Downloading..." to SkyBlueAccent
                            ModelInstallStatus.VERIFYING -> "Verifying..." to SkyBlueAccent
                            ModelInstallStatus.ERROR -> "Model Error" to ErrorCoral
                            ModelInstallStatus.NOT_INSTALLED -> "Model Not Installed" to AmberWarning
                        }
                        StatusPill(label = modelLabel, color = modelColor, icon = Icons.Default.Memory)

                        StatusPill(
                            label = if (isOnline) "Online (Model Download Available)" else "Offline Mode",
                            color = if (isOnline) SkyBlueAccent else EmeraldPrimary,
                            icon = if (isOnline) Icons.Default.Wifi else Icons.Default.CloudOff
                        )

                        StatusPill(
                            label = "ASR: ${voiceSnapshot.state.name}",
                            color = if (voiceSnapshot.state.name == "ERROR") ErrorCoral else SkyBlueAccent,
                            icon = Icons.Default.GraphicEq
                        )
                    }
                }
            }
        }

        // Floating Button Toggle Card
        item {
            AlawniCard(
                borderColor = if (isFloatingRunning) EmeraldPrimary else MaterialTheme.colorScheme.outline
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Floating Voice Button",
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = if (isFloatingRunning) {
                                "Active above other apps. Tap to speak, tap again to execute, long-press for panel."
                            } else {
                                "Show circular voice orb above all apps for hands-free English commands."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Switch(
                        checked = isFloatingRunning,
                        onCheckedChange = { onToggleFloating() },
                        modifier = Modifier.testTag("toggle_floating_button")
                    )
                }
            }
        }

        // Diagnostics: Test Mic & Test Model
        item {
            AlawniCard {
                Text("Quick Diagnostics", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Mic check: $micTestLevel",
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyBlueAccent
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    FilledTonalButton(
                        onClick = onTestMic,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_mic_button")
                    ) {
                        Icon(Icons.Default.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test Mic")
                    }
                    Button(
                        onClick = onTestModel,
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_model_button")
                    ) {
                        Icon(Icons.Default.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Test Model")
                    }
                }
            }
        }

        // Last Recognized & Executed Command
        item {
            AlawniCard {
                Text("Last Recognized & Executed", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Speech Text: ${voiceSnapshot.lastRecognizedText.ifBlank { "No command spoken yet" }}",
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Execution Result: ${voiceSnapshot.lastExecutionMessage.ifBlank { "Waiting for command" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = when (voiceSnapshot.lastSuccess) {
                        true -> EmeraldPrimary
                        false -> ErrorCoral
                        null -> MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { onNavigate(AppRoute.ModelManager) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_model_settings_button")
                    ) {
                        Icon(Icons.Default.Storage, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Model Setup")
                    }
                    OutlinedButton(
                        onClick = { onNavigate(AppRoute.CommandManager) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_command_manager_button")
                    ) {
                        Icon(Icons.Default.Terminal, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Commands")
                    }
                }
            }
        }

        // All Tools & Modules Hub (9 pages accessible cleanly)
        item {
            AlawniCard {
                Text("Assistant Modules", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    QuickNavRow("Voice Assistant", Icons.Default.RecordVoiceOver, "nav_voice_assistant") {
                        onNavigate(AppRoute.VoiceAssistant)
                    }
                    QuickNavRow("AI Model Manager", Icons.Default.Storage, "nav_model_manager") {
                        onNavigate(AppRoute.ModelManager)
                    }
                    QuickNavRow("Command Manager & Aliases", Icons.Default.Terminal, "nav_command_manager") {
                        onNavigate(AppRoute.CommandManager)
                    }
                    QuickNavRow("Command History", Icons.Default.History, "nav_command_history") {
                        onNavigate(AppRoute.CommandHistory)
                    }
                    QuickNavRow("Permissions & Accessibility", Icons.Default.Security, "nav_permissions") {
                        onNavigate(AppRoute.Permissions)
                    }
                    QuickNavRow("Performance Monitor", Icons.Default.Speed, "nav_performance") {
                        onNavigate(AppRoute.PerformanceMonitor)
                    }
                    QuickNavRow("Settings", Icons.Default.Settings, "nav_settings") {
                        onNavigate(AppRoute.Settings)
                    }
                    QuickNavRow("About & Model Guide", Icons.Default.Info, "nav_about") {
                        onNavigate(AppRoute.About)
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickNavRow(
    title: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    FilledTonalButton(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(12.dp))
        Text(title, modifier = Modifier.weight(1f))
        Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
    }
}
