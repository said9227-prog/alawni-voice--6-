package com.example.speech

import kotlinx.serialization.Serializable

enum class ModelInstallStatus {
    NOT_INSTALLED,
    DOWNLOADING,
    VERIFYING,
    READY_UNLOADED,
    LOADING,
    READY_LOADED,
    ERROR
}

@Serializable
data class ModelFileEntry(
    val name: String,
    val sizeBytes: Long,
    val sha256: String,
    val required: Boolean = true
)

@Serializable
data class ModelManifest(
    val modelName: String = "Moonshine Tiny (English)",
    val modelId: String = "moonshine-tiny-en",
    val version: String = "1.0.0-ort",
    val architecture: String = "MOONSHINE_MODEL_ARCH_TINY",
    val archCode: Int = 0,
    val runtimePackage: String = "ai.moonshine:moonshine-voice:0.1.6",
    val license: String = "MIT (Moonshine AI)",
    val files: List<ModelFileEntry> = emptyList(),
    val installedAtEpochMs: Long = 0L
)

data class ModelIntegrityReport(
    val isValid: Boolean,
    val runtimeCompatible: Boolean,
    val totalSizeBytes: Long,
    val checkedFiles: List<String>,
    val missingFiles: List<String>,
    val corruptFiles: List<String>,
    val summary: String
)

data class ModelDownloadState(
    val isDownloading: Boolean = false,
    val isCancelled: Boolean = false,
    val currentFile: String = "",
    val completedFiles: Int = 0,
    val totalFiles: Int = 3,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val progressFraction: Float = 0f,
    val statusText: String = "Not started",
    val errorMessage: String? = null
)

data class ResolvedRemoteFile(
    val name: String,
    val urls: List<String>,
    val expectedSizeBytes: Long = 0L,
    val knownSha256: String? = null
)
