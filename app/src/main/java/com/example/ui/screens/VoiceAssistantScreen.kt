package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.service.VoiceAssistantState
import com.example.service.VoiceUiSnapshot
import com.example.ui.components.AlawniCard
import com.example.ui.components.SectionTitle
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.NavyDeep
import com.example.ui.theme.SkyBlueAccent

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VoiceAssistantScreen(
    voiceSnapshot: VoiceUiSnapshot,
    amplitude: Float,
    onTriggerVoice: () -> Unit,
    onCancelListening: () -> Unit,
    onRunTextCommand: (String) -> Unit
) {
    var typedCommand by remember { mutableStateOf("") }
    val pulseScale by animateFloatAsState(
        targetValue = if (voiceSnapshot.state == VoiceAssistantState.LISTENING) {
            1f + (amplitude * 0.22f)
        } else 1f,
        label = "micPulse"
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            SectionTitle(
                title = "Voice Assistant",
                subtitle = "100% offline speech recognition via Moonshine Tiny"
            )
        }

        item {
            AlawniCard {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    val ringColor = when (voiceSnapshot.state) {
                        VoiceAssistantState.IDLE -> EmeraldPrimary
                        VoiceAssistantState.LISTENING -> EmeraldPrimary
                        VoiceAssistantState.PROCESSING,
                        VoiceAssistantState.EXECUTING -> SkyBlueAccent
                        VoiceAssistantState.SUCCESS -> EmeraldPrimary
                        VoiceAssistantState.ERROR -> ErrorCoral
                    }

                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(144.dp)
                            .scale(pulseScale)
                            .clip(CircleShape)
                            .background(ringColor.copy(alpha = 0.14f))
                            .border(3.dp, ringColor, CircleShape)
                            .clickable(onClick = onTriggerVoice)
                            .testTag("in_app_voice_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(96.dp)
                                .clip(CircleShape)
                                .background(NavyDeep)
                        ) {
                            when (voiceSnapshot.state) {
                                VoiceAssistantState.PROCESSING,
                                VoiceAssistantState.EXECUTING -> {
                                    CircularProgressIndicator(
                                        color = SkyBlueAccent,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                                VoiceAssistantState.SUCCESS -> {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Command succeeded",
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                                VoiceAssistantState.ERROR -> {
                                    Icon(
                                        Icons.Default.Warning,
                                        contentDescription = "Command error",
                                        tint = ErrorCoral,
                                        modifier = Modifier.size(40.dp)
                                    )
                                }
                                VoiceAssistantState.LISTENING -> {
                                    Icon(
                                        Icons.Default.GraphicEq,
                                        contentDescription = "Listening",
                                        tint = EmeraldPrimary,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                                VoiceAssistantState.IDLE -> {
                                    Icon(
                                        Icons.Default.Mic,
                                        contentDescription = "Tap to speak",
                                        tint = Color.White,
                                        modifier = Modifier.size(44.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = voiceSnapshot.state.name,
                        style = MaterialTheme.typography.titleLarge,
                        color = ringColor
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = voiceSnapshot.statusDetail,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (voiceSnapshot.state == VoiceAssistantState.LISTENING) {
                        Spacer(Modifier.height(10.dp))
                        OutlinedButton(
                            onClick = onCancelListening,
                            modifier = Modifier.testTag("cancel_listening_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel Recording")
                        }
                    }
                }
            }
        }

        // Parsed Output Card
        item {
            AlawniCard {
                Text("Pipeline Output", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text("Recognized Text:", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = voiceSnapshot.lastRecognizedText.ifBlank { "—" },
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(8.dp))
                Text("Extracted Internal Command (JSON):", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = voiceSnapshot.lastCommandJson.ifBlank { "{}" },
                    style = MaterialTheme.typography.labelSmall,
                    color = SkyBlueAccent
                )
                Spacer(Modifier.height(8.dp))
                Text("Action Result:", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = voiceSnapshot.lastExecutionMessage.ifBlank { "—" },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (voiceSnapshot.lastSuccess == false) ErrorCoral else EmeraldPrimary
                )
            }
        }

        // Command Engine Direct Test Card
        item {
            AlawniCard {
                Text("Test Command Engine", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = typedCommand,
                        onValueChange = { typedCommand = it },
                        label = { Text("Enter English command") },
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("typed_command_input")
                    )
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = {
                            if (typedCommand.isNotBlank()) {
                                onRunTextCommand(typedCommand)
                            }
                        },
                        modifier = Modifier.testTag("run_typed_command_button")
                    ) {
                        Icon(Icons.Default.PlayArrow, contentDescription = "Execute command")
                    }
                }
                Spacer(Modifier.height(10.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        "Open camera",
                        "Open settings",
                        "Turn on flashlight",
                        "Turn off flashlight",
                        "Scroll down",
                        "Go home"
                    ).forEach { sample ->
                        AssistChip(
                            onClick = {
                                typedCommand = sample
                                onRunTextCommand(sample)
                            },
                            label = { Text(sample) }
                        )
                    }
                }
            }
        }
    }
}
