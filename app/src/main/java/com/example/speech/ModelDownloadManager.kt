package com.example.speech

import ai.moonshine.voice.JNI
import ai.moonshine.voice.Transcriber
import ai.moonshine.voice.TranscriberOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.concurrent.TimeUnit

class ModelDownloadManager(
    private val storageManager: ModelStorageManager,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val _downloadState = MutableStateFlow(ModelDownloadState())
    val downloadState: StateFlow<ModelDownloadState> = _downloadState.asStateFlow()

    @Volatile
    private var activeJob: Job? = null

    fun resolveOfficialTinyFiles(): List<ResolvedRemoteFile> {
        val fromNative = runCatching {
            val manifestJson = Transcriber.getSttDependencies(
                "en",
                listOf(TranscriberOption("model_arch", JNI.MOONSHINE_MODEL_ARCH_TINY.toString()))
            )
            parseNativeDependencyManifest(manifestJson)
        }.getOrNull()

        if (!fromNative.isNullOrEmpty()) {
            return fromNative
        }

        // Official Moonshine CDN + HuggingFace mirrors for moonshine-tiny-en
        return listOf(
            ResolvedRemoteFile(
                name = "encoder_model.ort",
                urls = listOf(
                    "https://download.moonshine.ai/model/tiny-en/quantized/tiny-en/encoder_model.ort",
                    "https://huggingface.co/onnx-community/moonshine-tiny-ONNX/resolve/main/ort/encoder_model.ort"
                ),
                expectedSizeBytes = 10_500_000L
            ),
            ResolvedRemoteFile(
                name = "decoder_model_merged.ort",
                urls = listOf(
                    "https://download.moonshine.ai/model/tiny-en/quantized/tiny-en/decoder_model_merged.ort",
                    "https://huggingface.co/onnx-community/moonshine-tiny-ONNX/resolve/main/ort/decoder_model_merged.ort"
                ),
                expectedSizeBytes = 16_800_000L
            ),
            ResolvedRemoteFile(
                name = "tokenizer.bin",
                urls = listOf(
                    "https://download.moonshine.ai/model/tiny-en/quantized/tiny-en/tokenizer.bin",
                    "https://huggingface.co/onnx-community/moonshine-tiny-ONNX/resolve/main/ort/tokenizer.bin"
                ),
                expectedSizeBytes = 250_000L
            )
        )
    }

    suspend fun fetchTotalRemoteSizeBytes(): Long = withContext(Dispatchers.IO) {
        val files = resolveOfficialTinyFiles()
        var total = 0L
        for (file in files) {
            val size = queryContentLength(file.urls)
            total += if (size > 0L) size else file.expectedSizeBytes
        }
        total.coerceAtLeast(ModelStorageManager.ESTIMATED_MODEL_SIZE_BYTES)
    }

    suspend fun downloadModel(customTreeUri: String?): Result<ModelIntegrityReport> = coroutineScope {
        val job = coroutineContext[Job]
        activeJob = job
        val stagingDir = storageManager.getStagingDir().apply { mkdirs() }
        val files = resolveOfficialTinyFiles()

        _downloadState.value = ModelDownloadState(
            isDownloading = true,
            totalFiles = files.size,
            totalBytes = files.sumOf { it.expectedSizeBytes }.coerceAtLeast(1L),
            statusText = "Checking model files & size..."
        )

        try {
            withContext(Dispatchers.IO) {
                val resolvedSizes = files.map { file ->
                    val len = queryContentLength(file.urls)
                    if (len > 0L) len else file.expectedSizeBytes
                }
                val totalExpected = resolvedSizes.sum().coerceAtLeast(1L)
                var completedBytesBeforeCurrent = 0L

                files.forEachIndexed { index, remoteFile ->
                    if (!isActive) throw CancellationException("Download cancelled")
                    val partFile = File(stagingDir, "${remoteFile.name}.part")
                    val finalFile = File(stagingDir, remoteFile.name)

                    if (finalFile.exists() && finalFile.length() > 0L) {
                        completedBytesBeforeCurrent += finalFile.length()
                        return@forEachIndexed
                    }

                    downloadWithRetries(
                        remoteFile = remoteFile,
                        partFile = partFile,
                        finalFile = finalFile,
                        fileIndex = index,
                        totalFiles = files.size,
                        baseBytes = completedBytesBeforeCurrent,
                        totalBytes = totalExpected
                    )
                    completedBytesBeforeCurrent += finalFile.length()
                }
            }

            _downloadState.value = _downloadState.value.copy(
                statusText = "Verifying integrity & SHA-256..."
            )
            val result = storageManager.finalizeFromStaging(stagingDir, customTreeUri)
            result.fold(
                onSuccess = { report ->
                    _downloadState.value = ModelDownloadState(
                        isDownloading = false,
                        completedFiles = files.size,
                        totalFiles = files.size,
                        bytesDownloaded = report.totalSizeBytes,
                        totalBytes = report.totalSizeBytes,
                        progressFraction = 1f,
                        statusText = "Installed & verified"
                    )
                },
                onFailure = { err ->
                    _downloadState.value = _downloadState.value.copy(
                        isDownloading = false,
                        statusText = "Verification failed",
                        errorMessage = err.message ?: "Model integrity check failed"
                    )
                }
            )
            result
        } catch (ce: CancellationException) {
            _downloadState.value = _downloadState.value.copy(
                isDownloading = false,
                isCancelled = true,
                statusText = "Download paused/cancelled (resume supported)"
            )
            Result.failure(ce)
        } catch (t: Throwable) {
            _downloadState.value = _downloadState.value.copy(
                isDownloading = false,
                statusText = "Download failed",
                errorMessage = t.message ?: "Network error while downloading model"
            )
            Result.failure(t)
        } finally {
            activeJob = null
        }
    }

    fun cancelDownload() {
        activeJob?.cancel()
        _downloadState.value = _downloadState.value.copy(
            isDownloading = false,
            isCancelled = true,
            statusText = "Cancelled"
        )
    }

    private suspend fun downloadWithRetries(
        remoteFile: ResolvedRemoteFile,
        partFile: File,
        finalFile: File,
        fileIndex: Int,
        totalFiles: Int,
        baseBytes: Long,
        totalBytes: Long
    ) {
        var lastError: Throwable? = null
        for (url in remoteFile.urls) {
            for (attempt in 1..3) {
                try {
                    downloadSingleAttempt(
                        url = url,
                        fileName = remoteFile.name,
                        partFile = partFile,
                        finalFile = finalFile,
                        fileIndex = fileIndex,
                        totalFiles = totalFiles,
                        baseBytes = baseBytes,
                        totalBytes = totalBytes
                    )
                    return
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    lastError = t
                    if (attempt < 3) delay(800L * attempt)
                }
            }
        }
        throw IOException("Failed downloading ${remoteFile.name}: ${lastError?.message}", lastError)
    }

    private suspend fun downloadSingleAttempt(
        url: String,
        fileName: String,
        partFile: File,
        finalFile: File,
        fileIndex: Int,
        totalFiles: Int,
        baseBytes: Long,
        totalBytes: Long
    ) = withContext(Dispatchers.IO) {
        val existingBytes = if (partFile.exists()) partFile.length() else 0L
        val requestBuilder = Request.Builder().url(url)
        if (existingBytes > 0L) {
            requestBuilder.addHeader("Range", "bytes=$existingBytes-")
        }

        client.newCall(requestBuilder.build()).execute().use { response ->
            if (!response.isSuccessful && response.code != 206) {
                throw IOException("HTTP ${response.code} for $fileName")
            }
            val body = response.body ?: throw IOException("Empty response body for $fileName")
            val append = response.code == 206 && existingBytes > 0L
            val startOffset = if (append) existingBytes else 0L
            val contentLength = body.contentLength()
            val expectedOverallTotal = if (contentLength > 0) {
                maxOf(totalBytes, baseBytes + startOffset + contentLength)
            } else totalBytes

            var downloadedForFile = startOffset
            val buffer = ByteArray(16 * 1024)

            body.byteStream().use { input ->
                FileOutputStream(partFile, append).use { output ->
                    while (isActive) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                        downloadedForFile += read
                        val globalDownloaded = baseBytes + downloadedForFile
                        val pct = (globalDownloaded.toFloat() / expectedOverallTotal.toFloat()).coerceIn(0f, 1f)
                        _downloadState.value = ModelDownloadState(
                            isDownloading = true,
                            currentFile = fileName,
                            completedFiles = fileIndex,
                            totalFiles = totalFiles,
                            bytesDownloaded = globalDownloaded,
                            totalBytes = expectedOverallTotal,
                            progressFraction = pct,
                            statusText = "Downloading $fileName (${(pct * 100).toInt()}%)"
                        )
                    }
                    output.flush()
                }
            }
            if (!isActive) throw CancellationException("Cancelled")
            if (finalFile.exists()) finalFile.delete()
            if (!partFile.renameTo(finalFile)) {
                partFile.copyTo(finalFile, overwrite = true)
                partFile.delete()
            }
        }
    }

    private fun queryContentLength(urls: List<String>): Long {
        for (url in urls) {
            try {
                val req = Request.Builder().url(url).head().build()
                client.newCall(req).execute().use { resp ->
                    if (resp.isSuccessful) {
                        val len = resp.header("Content-Length")?.toLongOrNull() ?: -1L
                        if (len > 0L) return len
                    }
                }
            } catch (_: Throwable) {
            }
        }
        return -1L
    }

    internal fun parseNativeDependencyManifest(manifestJson: String): List<ResolvedRemoteFile> {
        val result = mutableListOf<ResolvedRemoteFile>()
        val root = JSONObject(manifestJson)
        val groups = root.optJSONArray("groups") ?: return emptyList()
        for (i in 0 until groups.length()) {
            val group = groups.getJSONObject(i)
            val baseUrl = group.optString("base_url").trimEnd('/')
            val files = group.optJSONArray("files") ?: continue
            for (j in 0 until files.length()) {
                val fileObj = files.getJSONObject(j)
                val name = fileObj.getString("name").substringAfterLast('/')
                val rawUrl = fileObj.optString("url")
                val fullUrl = when {
                    rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
                    rawUrl.isNotBlank() && baseUrl.isNotBlank() -> "$baseUrl/${rawUrl.trimStart('/')}"
                    baseUrl.isNotBlank() -> "$baseUrl/$name"
                    else -> ""
                }
                val fallbackHf = "https://huggingface.co/onnx-community/moonshine-tiny-ONNX/resolve/main/ort/$name"
                val urls = listOfNotNull(fullUrl.takeIf { it.isNotBlank() }, fallbackHf).distinct()
                val size = fileObj.optLong("size", 0L)
                val sha = fileObj.optString("sha256").takeIf { it.isNotBlank() }
                result.add(ResolvedRemoteFile(name = name, urls = urls, expectedSizeBytes = size, knownSha256 = sha))
            }
        }
        return result
    }
}
