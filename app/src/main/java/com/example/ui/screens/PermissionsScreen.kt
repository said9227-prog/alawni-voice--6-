package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.AlawniCard
import com.example.ui.components.SectionTitle
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.SkyBlueAccent
import com.example.ui.viewmodel.PermissionStatusSnapshot

@Composable
fun PermissionsScreen(
    permissions: PermissionStatusSnapshot,
    onRefreshPermissions: () -> Unit
) {
    val context = LocalContext.current

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        onRefreshPermissions()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SectionTitle(
                title = "Permissions & Privacy",
                subtitle = "Grant each permission only when needed. All audio stays strictly on-device."
            )
        }

        item {
            PermissionItemCard(
                title = "Microphone (RECORD_AUDIO)",
                description = "Needed strictly when you tap the floating or in-app mic button to capture English voice commands locally.",
                icon = Icons.Default.Mic,
                isGranted = permissions.recordAudioGranted,
                buttonLabel = if (permissions.recordAudioGranted) "Granted" else "Grant Microphone",
                buttonTag = "grant_mic_permission_button",
                onAction = {
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            )
        }

        item {
            PermissionItemCard(
                title = "Floating Overlay (SYSTEM_ALERT_WINDOW)",
                description = "Allows ALAWNI VOICE to display the circular floating voice button above other applications.",
                icon = Icons.Default.Layers,
                isGranted = permissions.overlayGranted,
                buttonLabel = if (permissions.overlayGranted) "Enabled" else "Open Overlay Settings",
                buttonTag = "grant_overlay_permission_button",
                onAction = {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:${context.packageName}")
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                }
            )
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            item {
                PermissionItemCard(
                    title = "Notifications (POST_NOTIFICATIONS)",
                    description = "Required on Android 13+ to display the transparent foreground service notification while the floating orb is active.",
                    icon = Icons.Default.Notifications,
                    isGranted = permissions.notificationsGranted,
                    buttonLabel = if (permissions.notificationsGranted) "Granted" else "Grant Notifications",
                    buttonTag = "grant_notifications_permission_button",
                    onAction = {
                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                )
            }
        }

        item {
            PermissionItemCard(
                title = "Accessibility Service (Optional)",
                description = "Enables Back, Home, Recents, Scroll Up/Down, Screenshot, and tapping labeled UI controls. Protected against password & payment screens.",
                icon = Icons.Default.AccessibilityNew,
                isGranted = permissions.accessibilityEnabled,
                buttonLabel = if (permissions.accessibilityEnabled) "Enabled in Settings" else "Enable Accessibility",
                buttonTag = "open_accessibility_settings_button",
                onAction = {
                    context.startActivity(
                        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    )
                }
            )
        }

        item {
            AlawniCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.FlashlightOn, contentDescription = null, tint = SkyBlueAccent)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Flashlight & Camera Intents", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (permissions.hasFlashlightHardware) {
                                "Hardware torch ready via CameraManager without needing camera photo capture permission."
                            } else {
                                "No camera flash hardware reported on this device."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onRefreshPermissions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("refresh_permissions_button")
                ) {
                    Text("Refresh Permission Status")
                }
            }
        }
    }
}

@Composable
private fun PermissionItemCard(
    title: String,
    description: String,
    icon: ImageVector,
    isGranted: Boolean,
    buttonLabel: String,
    buttonTag: String,
    onAction: () -> Unit
) {
    AlawniCard(
        borderColor = if (isGranted) EmeraldPrimary.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outline
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(icon, contentDescription = null, tint = SkyBlueAccent, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            StatusPill(
                label = if (isGranted) "ACTIVE" else "REQUIRED",
                color = if (isGranted) EmeraldPrimary else AmberWarning,
                icon = if (isGranted) Icons.Default.CheckCircle else Icons.Default.Warning
            )
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onAction,
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isGranted) MaterialTheme.colorScheme.secondaryContainer else EmeraldPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(buttonTag)
        ) {
            Text(buttonLabel)
        }
    }
}
