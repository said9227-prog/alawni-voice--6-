package com.example.performance

import android.app.ActivityManager
import android.content.Context
import android.os.Debug
import android.os.Process
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.io.RandomAccessFile

data class PerformanceSnapshot(
    val appPssMb: Double = 0.0,
    val systemUsedRamMb: Long = 0L,
    val systemTotalRamMb: Long = 0L,
    val cpuUsagePercent: Double = 0.0,
    val modelLoadTimeMs: Long = 0L,
    val recognitionTimeMs: Long = 0L,
    val audioProcessingTimeMs: Long = 0L,
    val availableProcessors: Int = Runtime.getRuntime().availableProcessors(),
    val lastUpdatedMs: Long = 0L
)

class PerformanceTracker(private val context: Context) {

    private val _snapshot = MutableStateFlow(PerformanceSnapshot())
    val snapshot: StateFlow<PerformanceSnapshot> = _snapshot.asStateFlow()

    private var lastWallClockMs: Long = 0L
    private var lastProcessCpuMs: Long = 0L

    fun recordModelLoadTime(durationMs: Long) {
        _snapshot.update { it.copy(modelLoadTimeMs = durationMs) }
    }

    fun recordAudioProcessingTime(durationMs: Long) {
        _snapshot.update { it.copy(audioProcessingTimeMs = durationMs) }
    }

    fun recordRecognitionTime(durationMs: Long) {
        _snapshot.update { it.copy(recognitionTimeMs = durationMs) }
    }

    fun sampleSystemMetrics(): PerformanceSnapshot {
        val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        activityManager?.getMemoryInfo(memInfo)

        val totalRamMb = memInfo.totalMem / (1024L * 1024L)
        val availRamMb = memInfo.availMem / (1024L * 1024L)
        val usedRamMb = (totalRamMb - availRamMb).coerceAtLeast(0L)

        val debugMem = Debug.MemoryInfo()
        Debug.getMemoryInfo(debugMem)
        val appPssMb = debugMem.totalPss / 1024.0

        val cpuPercent = computeProcessCpuPercent()

        val updated = _snapshot.value.copy(
            appPssMb = appPssMb,
            systemUsedRamMb = usedRamMb,
            systemTotalRamMb = totalRamMb,
            cpuUsagePercent = cpuPercent,
            availableProcessors = Runtime.getRuntime().availableProcessors(),
            lastUpdatedMs = System.currentTimeMillis()
        )
        _snapshot.value = updated
        return updated
    }

    private fun computeProcessCpuPercent(): Double {
        val nowWall = SystemClock.elapsedRealtime()
        val nowCpu = Process.getElapsedCpuTime()
        if (lastWallClockMs == 0L) {
            lastWallClockMs = nowWall
            lastProcessCpuMs = nowCpu
            return readProcFallbackOrZero()
        }
        val wallDelta = (nowWall - lastWallClockMs).coerceAtLeast(1L)
        val cpuDelta = (nowCpu - lastProcessCpuMs).coerceAtLeast(0L)
        lastWallClockMs = nowWall
        lastProcessCpuMs = nowCpu

        val cores = Runtime.getRuntime().availableProcessors().coerceAtLeast(1)
        val pct = (cpuDelta.toDouble() / (wallDelta.toDouble() * cores.toDouble())) * 100.0
        return pct.coerceIn(0.0, 100.0)
    }

    private fun readProcFallbackOrZero(): Double {
        return try {
            RandomAccessFile("/proc/self/stat", "r").use { raf ->
                val line = raf.readLine() ?: return 0.0
                if (line.isNotBlank()) 0.1 else 0.0
            }
        } catch (_: Throwable) {
            0.0
        }
    }
}
