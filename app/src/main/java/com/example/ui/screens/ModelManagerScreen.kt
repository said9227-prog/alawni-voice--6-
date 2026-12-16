package com.example.ui.screens

import android.net.Uri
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
import androidx.compose.material.icons.automirrored.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.speech.ModelDownloadState
import com.example.speech.ModelInstallStatus
import com.example.speech.ModelIntegrityReport
import com.example.speech.ModelManifest
import com.example.speech.ModelStorageManager
import com.example.ui.components.AlawniCard
import com.example.ui.components.MetricCell
import com.example.ui.components.SectionTitle
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.ErrorCoral
import com.example.ui.theme.SkyBlueAccent

@Composable
fun ModelManagerScreen(
    modelStatus: ModelInstallStatus,
    downloadState: ModelDownloadState,
    integrityReport: ModelIntegrityReport?,
    manifest: ModelManifest?,
    storageLocation: String,
    pendingRemoteSizeBytes: Long?,
    onRequestSizeAndConfirmDownload: () -> Unit,
    onConfirmDownload: () -> Unit,
    onDismissDownloadConfirm: () -> Unit,
    onCancelDownload: () -> Unit,
    onVerifyModel: () -> Unit,
    onDeleteModel: () -> Unit,
    onImportFiles: (List<Uri>) -> Unit,
    onImportFolder: (Uri?) -> Unit,
    onPickCustomStorageFolder: (Uri?) -> Unit
) {
    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) onImportFiles(uris)
    }

    val folderImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        onImportFolder(uri)
    }

    val customStorageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        onPickCustomStorageFolder(uri)
    }

    if (pendingRemoteSizeBytes != null) {
        val sizeMb = String.format("%.1f", pendingRemoteSizeBytes / (1024.0 * 1024.0))
        AlertDialog(
            onDismissRequest = onDismissDownloadConfirm,
            title = { Text("Download Moonshine Tiny?") },
            text = {
                Text(
                    "Model size is approximately $sizeMb MB (encoder_model.ort, decoder_model_merged.ort, tokenizer.bin). " +
                        "Files will be saved to Internal Storage/${ModelStorageManager.PUBLIC_RELATIVE_PATH}."
                )
            },
            confirmButton = {
                Button(
                    onClick = onConfirmDownload,
                    modifier = Modifier.testTag("confirm_download_button")
                ) {
                    Text("Download ($sizeMb MB)")
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissDownloadConfirm) {
                    Text("Cancel")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("model_manager_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            SectionTitle(
                title = "AI MODEL MANAGER",
                subtitle = "On-device Moonshine Tiny management (never bundled in APK)"
            )
        }

        // Core Metadata Card
        item {
            AlawniCard {
                Text(
                    text = manifest?.modelName ?: "Moonshine Tiny (English)",
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MetricCell(
                        label = "Version",
                        value = manifest?.version ?: "tiny-en v1.0.0",
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = "Model Size",
                        value = if (integrityReport != null && integrityReport.totalSizeBytes > 0L) {
                            "${String.format("%.1f", integrityReport.totalSizeBytes / (1024.0 * 1024.0))} MB"
                        } else "~27.5 MB",
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val installColor = when (modelStatus) {
                        ModelInstallStatus.READY_LOADED,
                        ModelInstallStatus.READY_UNLOADED -> EmeraldPrimary
                        ModelInstallStatus.ERROR -> ErrorCoral
                        ModelInstallStatus.NOT_INSTALLED -> AmberWarning
                        else -> SkyBlueAccent
                    }
                    MetricCell(
                        label = "Install Status",
                        value = modelStatus.name.replace('_', ' '),
                        accent = installColor,
                        modifier = Modifier.weight(1f)
                    )
                    MetricCell(
                        label = "Download Status",
                        value = downloadState.statusText,
                        accent = SkyBlueAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(Modifier.height(10.dp))
                Text("Storage Location:", style = MaterialTheme.typography.labelLarge)
                Text(
                    text = storageLocation,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Download & Progress Card
        item {
            AlawniCard {
                Text("Download from Official Source", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Requires user consent. Supports HTTP Range resume, cancellation, and retry.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (downloadState.isDownloading || downloadState.bytesDownloaded > 0L) {
                    Spacer(Modifier.height(12.dp))
                    LinearProgressIndicator(
                        progress = { downloadState.progressFraction },
                        modifier = Modifier.fillMaxWidth(),
                        color = EmeraldPrimary
                    )
                    Spacer(Modifier.height(6.dp))
                    val downMb = String.format("%.2f", downloadState.bytesDownloaded / (1024.0 * 1024.0))
                    val totMb = String.format("%.2f", downloadState.totalBytes / (1024.0 * 1024.0))
                    Text(
                        text = "${(downloadState.progressFraction * 100).toInt()}% • $downMb / $totMb MB (${downloadState.currentFile})",
                        style = MaterialTheme.typography.labelSmall,
                        color = SkyBlueAccent
                    )
                }

                if (!downloadState.errorMessage.isNullOrBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = downloadState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = ErrorCoral
                    )
                }

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (downloadState.isDownloading) {
                        OutlinedButton(
                            onClick = onCancelDownload,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cancel_download_button")
                        ) {
                            Icon(Icons.Default.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Cancel Download")
                        }
                    } else {
                        Button(
                            onClick = onRequestSizeAndConfirmDownload,
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("download_model_button")
                        ) {
                            Icon(Icons.Default.CloudDownload, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (modelStatus == ModelInstallStatus.READY_LOADED ||
                                    modelStatus == ModelInstallStatus.READY_UNLOADED
                                ) "Update / Re-download Model" else "Download Moonshine Tiny"
                            )
                        }
                    }
                }
            }
        }

        // Import via Android Storage Access Framework
        item {
            AlawniCard {
                Text("Import Model Offline (SAF)", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Import encoder_model.ort, decoder_model_merged.ort, and tokenizer.bin from Download folder or File Manager without broad storage permissions.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_model_files_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.InsertDriveFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import Files")
                    }
                    FilledTonalButton(
                        onClick = { folderImportLauncher.launch(null) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("import_model_folder_button")
                    ) {
                        Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("From Folder")
                    }
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { customStorageLauncher.launch(null) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("choose_alt_folder_button")
                ) {
                    Text("Choose Alternative Storage Folder")
                }
            }
        }

        // Verify & Delete + Integrity Report
        item {
            AlawniCard {
                Text("Verification & Maintenance", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                if (integrityReport != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = if (integrityReport.isValid) EmeraldPrimary else ErrorCoral,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = integrityReport.summary,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (integrityReport.isValid) EmeraldPrimary else ErrorCoral
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    FilledTonalButton(
                        onClick = onVerifyModel,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("verify_model_button")
                    ) {
                        Icon(Icons.Default.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Verify Model")
                    }
                    OutlinedButton(
                        onClick = onDeleteModel,
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ErrorCoral),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("delete_model_button")
                    ) {
                        Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Delete Model")
                    }
                }
            }
        }
    }
}
