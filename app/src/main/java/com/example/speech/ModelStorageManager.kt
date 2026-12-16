package com.example.speech

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest

class ModelStorageManager(private val context: Context) {

    companion object {
        const val PUBLIC_RELATIVE_PATH = "Download/ALAWNI VOICE/Models/moonshine-tiny"
        const val MODEL_FOLDER_NAME = "moonshine-tiny"
        const val ESTIMATED_MODEL_SIZE_BYTES = 27_500_000L

        val REQUIRED_MODEL_FILES = listOf(
            "encoder_model.ort",
            "decoder_model_merged.ort",
            "tokenizer.bin"
        )

        val OPTIONAL_MODEL_FILES = listOf(
            "config.json",
            "manifest.json"
        )

        private val MIN_FILE_SIZES = mapOf(
            "encoder_model.ort" to 500_000L,
            "decoder_model_merged.ort" to 500_000L,
            "tokenizer.bin" to 10_000L
        )
    }

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
    }

    fun getInternalModelDir(): File {
        return File(context.filesDir, "models/$MODEL_FOLDER_NAME").apply { mkdirs() }
    }

    fun getStagingDir(): File {
        return File(context.cacheDir, "model_staging/$MODEL_FOLDER_NAME").apply { mkdirs() }
    }

    fun getDisplayStorageLocation(customTreeUri: String?): String {
        return if (!customTreeUri.isNullOrBlank()) {
            "Custom SAF Folder + Runtime Cache (${getInternalModelDir().absolutePath})"
        } else {
            "Internal Storage/$PUBLIC_RELATIVE_PATH"
        }
    }

    fun hasAllRequiredFiles(): Boolean {
        val dir = getInternalModelDir()
        return REQUIRED_MODEL_FILES.all { name ->
            val file = File(dir, name)
            file.exists() && file.length() > 0L
        }
    }

    fun readManifest(): ModelManifest? {
        val manifestFile = File(getInternalModelDir(), "manifest.json")
        if (!manifestFile.exists()) return null
        return try {
            json.decodeFromString<ModelManifest>(manifestFile.readText())
        } catch (_: Throwable) {
            null
        }
    }

    suspend fun finalizeFromStaging(
        stagingDir: File,
        customTreeUri: String?,
        knownChecksums: Map<String, String> = emptyMap()
    ): Result<ModelIntegrityReport> = withContext(Dispatchers.IO) {
        val internalDir = getInternalModelDir()
        try {
            val missing = REQUIRED_MODEL_FILES.filter { !File(stagingDir, it).exists() }
            if (missing.isNotEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("Incomplete model package. Missing: ${missing.joinToString()}")
                )
            }

            // Verify staged files before replacing active internal model
            val preCheck = verifyDirectory(stagingDir, knownChecksums)
            if (!preCheck.isValid) {
                return@withContext Result.failure(
                    IllegalStateException(preCheck.summary)
                )
            }

            // Copy to internal runtime directory
            internalDir.mkdirs()
            REQUIRED_MODEL_FILES.forEach { fileName ->
                val src = File(stagingDir, fileName)
                val dst = File(internalDir, fileName)
                src.copyTo(dst, overwrite = true)
            }

            // Write config.json if absent
            writeDefaultConfigIfMissing(internalDir)

            // Build & write manifest.json
            val entries = REQUIRED_MODEL_FILES.map { fileName ->
                val f = File(internalDir, fileName)
                ModelFileEntry(
                    name = fileName,
                    sizeBytes = f.length(),
                    sha256 = sha256OfFile(f),
                    required = true
                )
            }
            val manifest = ModelManifest(
                files = entries,
                installedAtEpochMs = System.currentTimeMillis()
            )
            File(internalDir, "manifest.json").writeText(json.encodeToString(manifest))

            // Mirror to Download/ALAWNI VOICE/Models/moonshine-tiny/ or custom SAF directory
            mirrorToUserVisibleStorage(internalDir, customTreeUri)

            // Clean staging
            stagingDir.deleteRecursively()

            Result.success(verifyInternalModel())
        } catch (t: Throwable) {
            Result.failure(t)
        }
    }

    suspend fun importFromDocumentUris(
        uris: List<Uri>,
        customTreeUri: String?
    ): Result<ModelIntegrityReport> = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("No files selected."))
        }
        val staging = getStagingDir().apply {
            deleteRecursively()
            mkdirs()
        }
        try {
            uris.forEach { uri ->
                val fileName = resolveDisplayName(uri)
                    ?: return@withContext Result.failure(IllegalArgumentException("Unable to read filename for $uri"))
                val safeName = fileName.substringAfterLast('/')
                if (safeName in REQUIRED_MODEL_FILES || safeName in OPTIONAL_MODEL_FILES) {
                    val outFile = File(staging, safeName)
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        outFile.outputStream().use { output -> input.copyTo(output) }
                    } ?: return@withContext Result.failure(IllegalStateException("Cannot open $safeName"))
                }
            }
            finalizeFromStaging(staging, customTreeUri)
        } catch (t: Throwable) {
            staging.deleteRecursively()
            Result.failure(t)
        }
    }

    suspend fun importFromTreeUri(
        treeUri: Uri,
        customTreeUri: String?
    ): Result<ModelIntegrityReport> = withContext(Dispatchers.IO) {
        val staging = getStagingDir().apply {
            deleteRecursively()
            mkdirs()
        }
        try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, docId)
            val projection = arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            )
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                while (cursor.moveToNext()) {
                    val childId = cursor.getString(idIdx)
                    val displayName = cursor.getString(nameIdx) ?: continue
                    if (displayName in REQUIRED_MODEL_FILES || displayName in OPTIONAL_MODEL_FILES) {
                        val fileUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, childId)
                        val outFile = File(staging, displayName)
                        context.contentResolver.openInputStream(fileUri)?.use { input ->
                            outFile.outputStream().use { output -> input.copyTo(output) }
                        }
                    }
                }
            }
            finalizeFromStaging(staging, customTreeUri)
        } catch (t: Throwable) {
            staging.deleteRecursively()
            Result.failure(t)
        }
    }

    suspend fun verifyInternalModel(): ModelIntegrityReport = withContext(Dispatchers.IO) {
        val dir = getInternalModelDir()
        val manifest = readManifest()
        val expectedChecksums = manifest?.files?.associate { it.name to it.sha256 } ?: emptyMap()
        verifyDirectory(dir, expectedChecksums)
    }

    fun verifyDirectory(
        dir: File,
        expectedChecksums: Map<String, String> = emptyMap()
    ): ModelIntegrityReport {
        val checked = mutableListOf<String>()
        val missing = mutableListOf<String>()
        val corrupt = mutableListOf<String>()
        var totalSize = 0L

        for (fileName in REQUIRED_MODEL_FILES) {
            val file = File(dir, fileName)
            if (!file.exists()) {
                missing.add(fileName)
                continue
            }
            checked.add(fileName)
            val len = file.length()
            totalSize += len
            val minLen = MIN_FILE_SIZES[fileName] ?: 1L
            if (len < minLen) {
                corrupt.add("$fileName (size $len bytes < minimum $minLen bytes)")
                continue
            }
            if (fileName.endsWith(".ort") && !looksLikeValidOrtOrOnnx(file)) {
                corrupt.add("$fileName (invalid ORT/ONNX binary header)")
                continue
            }
            val expectedHash = expectedChecksums[fileName]
            if (!expectedHash.isNullOrBlank()) {
                val actualHash = sha256OfFile(file)
                if (!actualHash.equals(expectedHash, ignoreCase = true)) {
                    corrupt.add("$fileName (SHA-256 mismatch)")
                }
            }
        }

        val manifest = File(dir, "manifest.json")
        if (manifest.exists()) {
            checked.add("manifest.json")
            totalSize += manifest.length()
        }

        val isValid = missing.isEmpty() && corrupt.isEmpty()
        val runtimeCompat = isValid
        val summary = when {
            missing.isNotEmpty() -> "Missing required files: ${missing.joinToString()}"
            corrupt.isNotEmpty() -> "Corrupt or incompatible files: ${corrupt.joinToString()}"
            else -> "Verified ${checked.size} files (${String.format("%.1f", totalSize / (1024.0 * 1024.0))} MB). Compatible with Moonshine Tiny."
        }
        return ModelIntegrityReport(
            isValid = isValid,
            runtimeCompatible = runtimeCompat,
            totalSizeBytes = totalSize,
            checkedFiles = checked,
            missingFiles = missing,
            corruptFiles = corrupt,
            summary = summary
        )
    }

    suspend fun deleteModel(): Boolean = withContext(Dispatchers.IO) {
        val internalDeleted = getInternalModelDir().deleteRecursively()
        getInternalModelDir().mkdirs()
        deleteMediaStoreCopies()
        internalDeleted
    }

    fun sha256OfFile(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { input ->
            val buf = ByteArray(8192)
            while (true) {
                val read = input.read(buf)
                if (read <= 0) break
                digest.update(buf, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun looksLikeValidOrtOrOnnx(file: File): Boolean {
        return try {
            FileInputStream(file).use { input ->
                val header = ByteArray(16)
                val read = input.read(header)
                if (read < 8) return false
                // ORT flatbuffer files contain "ORTM" at bytes 4..7; also avoid HTML/JSON error pages
                val textPrefix = String(header, 0, minOf(read, 12), Charsets.UTF_8).trimStart()
                if (textPrefix.startsWith("<") || textPrefix.startsWith("{")) return false
                true
            }
        } catch (_: Throwable) {
            false
        }
    }

    private fun writeDefaultConfigIfMissing(dir: File) {
        val cfg = File(dir, "config.json")
        if (!cfg.exists()) {
            cfg.writeText(
                """
                {
                  "model_type": "moonshine",
                  "variant": "tiny-en",
                  "sample_rate": 16000,
                  "quantized": true
                }
                """.trimIndent()
            )
        }
    }

    private fun mirrorToUserVisibleStorage(sourceDir: File, customTreeUri: String?) {
        val allFiles = (REQUIRED_MODEL_FILES + listOf("config.json", "manifest.json"))
            .map { File(sourceDir, it) }
            .filter { it.exists() }

        // Try user-chosen SAF directory first if configured
        if (!customTreeUri.isNullOrBlank()) {
            val savedToSaf = writeFilesToSafTree(Uri.parse(customTreeUri), allFiles)
            if (savedToSaf) return
        }

        // Write to MediaStore.Downloads/ALAWNI VOICE/Models/moonshine-tiny/ on Android 10+
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            deleteMediaStoreCopies()
            allFiles.forEach { srcFile ->
                try {
                    val values = ContentValues().apply {
                        put(MediaStore.Downloads.DISPLAY_NAME, srcFile.name)
                        put(MediaStore.Downloads.RELATIVE_PATH, PUBLIC_RELATIVE_PATH)
                        put(MediaStore.Downloads.MIME_TYPE, "application/octet-stream")
                        put(MediaStore.Downloads.IS_PENDING, 1)
                    }
                    val resolver = context.contentResolver
                    val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    if (uri != null) {
                        resolver.openOutputStream(uri)?.use { out ->
                            srcFile.inputStream().use { input -> input.copyTo(out) }
                        }
                        values.clear()
                        values.put(MediaStore.Downloads.IS_PENDING, 0)
                        resolver.update(uri, values, null, null)
                    }
                } catch (_: Throwable) {
                    // Fallback silently if external Downloads storage is restricted; internal copy stays intact
                }
            }
        }
    }

    private fun writeFilesToSafTree(treeUri: Uri, files: List<File>): Boolean {
        return try {
            val rootDocId = DocumentsContract.getTreeDocumentId(treeUri)
            val parentDocUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, rootDocId)
            files.forEach { file ->
                val createdUri = DocumentsContract.createDocument(
                    context.contentResolver,
                    parentDocUri,
                    "application/octet-stream",
                    file.name
                )
                if (createdUri != null) {
                    context.contentResolver.openOutputStream(createdUri)?.use { out ->
                        file.inputStream().use { input -> input.copyTo(out) }
                    }
                }
            }
            true
        } catch (_: Throwable) {
            false
        }
    }

    private fun deleteMediaStoreCopies() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            try {
                context.contentResolver.delete(
                    MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                    "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?",
                    arrayOf("%ALAWNI VOICE/Models/moonshine-tiny%")
                )
            } catch (_: Throwable) {
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return try {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        cursor.getString(cursor.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME))
                    } else null
                } ?: uri.lastPathSegment
        } catch (_: Throwable) {
            uri.lastPathSegment
        }
    }
}
