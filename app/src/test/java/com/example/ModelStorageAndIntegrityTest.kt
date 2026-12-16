package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.speech.ModelStorageManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ModelStorageAndIntegrityTest {

    @Test
    fun `fresh install has no bundled model and verification reports missing files`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = ModelStorageManager(context)
        storage.getInternalModelDir().deleteRecursively()

        assertFalse(storage.hasAllRequiredFiles())
        val report = storage.verifyDirectory(storage.getInternalModelDir())
        assertFalse(report.isValid)
        assertEquals(3, report.missingFiles.size)
    }

    @Test
    fun `integrity verification detects corrupt html download masquerading as ort`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = ModelStorageManager(context)
        val tempDir = File(context.cacheDir, "test_corrupt_model").apply {
            deleteRecursively()
            mkdirs()
        }

        File(tempDir, "encoder_model.ort").writeBytes(("<html>404</html>" + "x".repeat(600_000)).toByteArray())
        File(tempDir, "decoder_model_merged.ort").writeBytes(ByteArray(600_000) { 0x42 })
        File(tempDir, "tokenizer.bin").writeBytes(ByteArray(20_000) { 0x11 })

        val report = storage.verifyDirectory(tempDir)
        assertFalse(report.isValid)
        assertTrue(report.corruptFiles.any { it.contains("encoder_model.ort") })
        tempDir.deleteRecursively()
    }

    @Test
    fun `integrity verification validates binary model files and sha256 checksums`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val storage = ModelStorageManager(context)
        val tempDir = File(context.cacheDir, "test_valid_model").apply {
            deleteRecursively()
            mkdirs()
        }

        val enc = File(tempDir, "encoder_model.ort").apply { writeBytes(ByteArray(600_000) { 0x4F }) }
        val dec = File(tempDir, "decoder_model_merged.ort").apply { writeBytes(ByteArray(600_000) { 0x52 }) }
        val tok = File(tempDir, "tokenizer.bin").apply { writeBytes(ByteArray(25_000) { 0x54 }) }

        val checksums = mapOf(
            "encoder_model.ort" to storage.sha256OfFile(enc),
            "decoder_model_merged.ort" to storage.sha256OfFile(dec),
            "tokenizer.bin" to storage.sha256OfFile(tok)
        )

        val validReport = storage.verifyDirectory(tempDir, checksums)
        assertTrue(validReport.isValid)
        assertTrue(validReport.runtimeCompatible)

        val mismatchReport = storage.verifyDirectory(
            tempDir,
            checksums + ("tokenizer.bin" to "0000000000000000")
        )
        assertFalse(mismatchReport.isValid)
        assertTrue(mismatchReport.corruptFiles.any { it.contains("SHA-256 mismatch") })
        tempDir.deleteRecursively()
    }
}
